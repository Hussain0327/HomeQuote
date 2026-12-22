# Java Learning Notes: Caching and Rate Limiting

Date: 2026-12-22.

These notes explain the Java changes in today's working tree.
They cover quote caching, request rate limiting, and their tests.
The REST controller already existed before these changes.

## What changed and why

Previously, each `getQuote(id)` call queried the repository.
Repeated reads now reuse a cached quote to reduce database work.
API requests also pass through a filter that limits each client's request rate.

Read these files alongside this guide:

* [CacheConfig][cache-config] enables Spring's caching advice.
* [QuoteService][quote-service] declares which reads to cache and when to evict.
* [RateLimitFilter][rate-filter] implements a token bucket per client IP.
* [QuoteServiceCacheTest][cache-test] exercises caching through Spring.
* [RateLimitFilterTest][filter-test] tests request admission with a fake clock.
* [QuoteStatusTest][status-test] distinguishes enum names from display labels.

The Maven changes add `spring-boot-starter-cache` and Caffeine.
The starter supplies Spring's cache integration; Caffeine holds entries in RAM.
[Spring Boot's caching reference][boot-cache] explains that integration.

## 1. Follow a quote read through the cache

`CacheConfig` uses `@Configuration` and `@EnableCaching`.
Its annotations configure behavior around other beans, even with an empty body.
This project class is not Spring's similarly named `@CacheConfig` annotation.

`QuoteService.getQuote(UUID id)` now declares
`@Cacheable(cacheNames = "quotes", key = "#id", sync = true)`.

* `quotes` selects the named cache.
* `#id` is a Spring Expression Language expression for the method argument.
  The key is the quote's UUID, not the literal text `"#id"`.
* `sync = true` coordinates concurrent cache misses for the same key.
  It does not make the returned `Quote` thread-safe or lock database writes.

For a call from the controller through the Spring-managed service:

1. Spring looks for the UUID in `quotes`.
1. On a miss, it runs `getQuote`, which reads the repository.
1. A successful result becomes the cached value.
1. A later hit returns that value without executing the method body.

`listQuotes()` remains uncached.
`createQuote()` saves a new quote but does not populate this cache.
A missing ID still raises `QuoteNotFoundException`.

The [application settings][app-settings] configure
`maximumSize=1000,expireAfterWrite=10m`.
The cache has a size bound of 1,000 entries and a ten-minute entry lifetime.
Reading an entry does not restart its write-based lifetime.
An expired entry is reloaded on a later lookup; this is not a refresh job.
See [Caffeine's eviction guide][caffeine-eviction] for the policy semantics.

## 2. Understand why internal calls behave differently

Spring applies caching through a proxy: an object around the service that
intercepts calls from other beans.
Calls between methods on the same service object bypass that proxy.
This is Spring's documented [self-invocation behavior][spring-cache].

`acceptQuote(id)` and `rejectQuote(id)` call `getQuote(id)` internally.
Those calls execute the repository read instead of consulting the cache.
They run inside the write method's transaction.
This matters because lifecycle decisions must use database state rather than a
possibly stale cached object.
Optimistic locking still detects competing database updates.

For example, suppose the cache contains a generated quote, but a separate
repository write has rejected it.
Calling `acceptQuote(id)` loads the rejected state and fails the domain check.
`acceptIgnoresTheCacheAndReadsCurrentState` tests this exact situation.

**Learning point:** method annotations affect calls intercepted by Spring.
Creating a service directly with `new` does not exercise caching advice.

## 3. Evict after a successful change

`acceptQuote`, `rejectQuote`, and `deleteQuote` each have
`@CacheEvict(cacheNames = "quotes", key = "#id")`.
They remove one entry so a subsequent read can load current database state.
They do not replace the cached value with their return value.
By default, eviction follows successful invocation; an exception skips it.
See the [`CacheEvict` contract][cache-evict].

`CacheConfig` sets the cache advice order to `Ordered.LOWEST_PRECEDENCE - 1`.
This wraps the default transaction advice with the cache advice.
For a write whose transaction starts at the service boundary, the intended
sequence is:

```text
Enter cache advice
  Begin transaction
    Read current quote, apply domain rules, save or delete
  Commit transaction
Evict the quote's cached entry
Return to caller
```

Evicting before commit could let a reader refill the cache from old database
state during the write.
The configured order addresses that ordering problem.
It is not a guarantee of consistency for every possible concurrent schedule.

If a caller already owns an outer transaction, the service joins it.
Returning from the service does not commit that outer transaction.
The current cache configuration does not defer eviction to that later commit.
The new cache tests do not verify this case or concurrent read/write races.

## 4. Separate object lifetime from cache lifetime

A cached `Quote` is a shared Java object reference, not a fresh copy per caller.
Although the cache is safe for concurrent access, `Quote` is mutable.
Treat objects returned by `getQuote` as read-only and make lifecycle changes
through the service methods.

Two different expiration rules now exist:

| Rule | Meaning | Time source |
| --- | --- | --- |
| Ten-minute cache expiry | Reload an entry on the next lookup | Caffeine ticker |
| Thirty-day quote expiry | Active quote becomes `EXPIRED` | Injected `Clock` |

`Quote.getStatus()` derives expiry each time it is called.
A cached generated quote can therefore report `EXPIRED` without a database
write or a new cache entry.
Accepted and rejected quotes keep their terminal status.

`cachedQuoteStillExpires` advances `MutableClock` by thirty days.
That tests the domain rule while the quote is cached.
It does **not** test the ten-minute cache expiry: Caffeine has its own ticker.

## 5. Work through the token bucket

`RateLimitFilter` is a Spring component extending `OncePerRequestFilter`.
It checks the servlet path and applies to paths starting with `/api/`.
Requests outside that prefix continue without consuming a token.
Allowed API requests continue through `FilterChain.doFilter` to the application.

The filter keys a `Cache<String, Bucket>` by `request.getRemoteAddr()`.
Each IP gets a bucket that starts full.
The current defaults are capacity 20 and refill rate 5 tokens per second.
Capacity controls a burst; refill rate controls recovery over time.
This is not a fixed counter reset every second.

Each call to `secondsUntilAllowed()` performs these steps:

1. Calculate elapsed seconds since the previous refill calculation.
1. Add `elapsedSeconds * refillPerSecond` tokens, capped at capacity.
1. If at least one token is available, consume it and return zero.
1. Otherwise, return `ceil((1 - tokens) / refillPerSecond)` seconds to wait.

Tokens are `double` values because refill can produce fractions.
Time is calculated lazily when a request arrives; no refill thread is needed.
Negative elapsed time is clamped to zero so that calculation cannot subtract
tokens when the wall clock moves backward.

The test uses capacity 2 and refill rate 0.5 to make the arithmetic visible:

| Event | Available tokens after refill | Result |
| --- | ---: | --- |
| First request | 2 | Allowed; 1 remains |
| Second request, same instant | 1 | Allowed; 0 remain |
| Third request, same instant | 0 | Rejected; retry after 2 seconds |
| One second later | 0.5 | Rejected; retry after 1 second |
| Another second later | 1 | Allowed; 0 remain |

For a rejected request, the filter sets HTTP 429, a `Retry-After` header, and
an `application/problem+json` body, then stops the chain.
It writes that response itself because rejection happens before the controller.
Even requests that would hit the quote cache must pass this filter.

### Why synchronization and bounded storage both matter

`Bucket` is a private, non-static inner class.
It can access the enclosing filter's capacity, refill rate, and clock.
Each bucket holds its own mutable `tokens` and `lastRefill` fields.

`secondsUntilAllowed()` is `synchronized`.
Refilling, checking, and consuming a token therefore happen under one bucket's
monitor lock.
Without that lock, two threads could both observe the last available token.
Different buckets do not share this monitor.
A thread-safe cache alone would not protect mutations inside each bucket.

The bucket cache uses `maximumSize(10_000)` and an idle timeout of
`ceil(capacity / refillPerSecond)` seconds: four seconds at the defaults.
After that much inactivity, a bucket would be full anyway.
Discarding it and starting full on the next request preserves that behavior
under normal forward time progression.
Unlike quote entries, bucket expiry is measured since the last access.

Both caches are local to one application process.
Restarting loses their state, and separate instances do not share it.
Size-based eviction can discard a client's bucket before it refills.
Clients sharing an observed IP share a limit; behind a proxy, that observed IP
may be the proxy's address.
These are limits of the present design, not guarantees of a global client quota.

## 6. Read the tests as executable lessons

`RateLimitFilterTest` creates the filter directly with a `MutableClock` and
mock servlet objects.
Its five tests cover exhaustion, fractional refill, the capacity ceiling,
independent clients, and bypassing non-API paths.
The helper also checks whether the request reached the filter chain.
Advancing a clock avoids slow and timing-sensitive sleeps.

`QuoteServiceCacheTest` uses `@SpringBootTest` and the `test` profile.
It needs the real Spring proxy and the isolated PostgreSQL test database.
Its six tests cover repeated reads, eviction after accept/reject/delete,
fresh reads for decisions, and domain expiry of a cached quote.

In `repeatedReadsSkipTheDatabase`, setup first loads a quote into the cache.
The test then deletes the database rows directly and successfully reads the ID.
That makes cache reuse observable, while also showing that direct database
writes bypass service eviction.
These tests clear the test database's `quotes` table during setup.

Today's `QuoteStatusTest` change asserts that `name()` and `toString()` return
equal strings.
`QuoteStatus` does not override `toString()`, so it returns names such as
`GENERATED`; `getDisplayName()` returns labels such as `Generated`.
This is a Java enum contract test, not an HTTP serialization test.

Run the focused unit tests without a database:

```bash
./mvnw test -Dtest=RateLimitFilterTest,QuoteStatusTest
```

After verifying that the test profile targets the isolated test database:

```bash
./mvnw test -Dtest=QuoteServiceCacheTest
```

See [Testing](TESTING.md) for database setup and the full coverage gate.
The current tests do not establish cache TTL eviction, concurrent cache misses,
concurrent bucket consumption, proxy address handling, or outer-transaction
cache correctness.
Those are useful next exercises rather than completed coverage claims.

## Check your understanding

* Why can a controller's `getQuote` call hit the cache while `acceptQuote`'s
  internal `getQuote` call reads the repository?
* Why would removing `synchronized` still be unsafe with a concurrent cache?
* Why does advancing `MutableClock` not prove Caffeine's ten-minute expiry?
* After a burst of 20 requests, how long does a default bucket need to recover
  one token, and why can `Retry-After` still say one second?

Answers: proxy interception; mutable bucket state needs its own lock; the clock
and ticker are separate; one token takes 0.2 seconds, but the response rounds
the wait upward to whole seconds.

[cache-config]: ../src/main/java/com/hussain/homequote/config/CacheConfig.java
[quote-service]: ../src/main/java/com/hussain/homequote/service/QuoteService.java
[rate-filter]: ../src/main/java/com/hussain/homequote/config/RateLimitFilter.java
[cache-test]: ../src/test/java/com/hussain/homequote/service/QuoteServiceCacheTest.java
[filter-test]: ../src/test/java/com/hussain/homequote/config/RateLimitFilterTest.java
[status-test]: ../src/test/java/com/hussain/homequote/domain/QuoteStatusTest.java
[app-settings]: ../src/main/resources/application.yaml
[boot-cache]: https://docs.spring.io/spring-boot/reference/io/caching.html
[spring-cache]: https://docs.spring.io/spring-framework/reference/integration/cache/annotations.html
[cache-evict]: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/cache/annotation/CacheEvict.html
[caffeine-eviction]: https://github.com/ben-manes/caffeine/wiki/Eviction
