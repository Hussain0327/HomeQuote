# Architecture

HomeQuote is a layered Spring Boot application.
Business rules live in plain Java classes, and Spring is confined to wiring,
transactions, caching, HTTP handling, and persistence.

For a guided explanation of the latest Java changes, read the
[caching and rate-limiting learning notes](JAVA_LEARNING_2026-12-22.md).

## Layers

| Layer       | Package        | Spring?           | Responsibility                               |
| ----------- | -------------- | ----------------- | -------------------------------------------- |
| Domain      | `domain`       | No                | Validation, quote lifecycle, expiration      |
| Engine      | `engine`       | `@Component` only | Premium and risk calculations                |
| Repository  | `repository`   | No                | `QuoteRepository` port used by the service   |
| Persistence | `persistence`  | Yes               | JPA entity, mapping, PostgreSQL adapter      |
| Service     | `service`      | Yes               | Orchestration and transaction boundaries     |
| Controller  | `controller`   | Yes               | Quote HTTP endpoints                         |
| DTO         | `dto`          | Validation annotations | Request validation and response mapping |
| Exception   | `exception`    | Advice class only | Application exceptions and HTTP error mapping |
| Config      | `config`       | Yes               | Clock, cache advice, and rate-limit filter   |

Dependencies point inward.
The service depends on the `QuoteRepository` interface, not on JPA, so the
persistence technology can change without touching business code.

```mermaid
flowchart TD
    subgraph Spring
        S[QuoteService]
        P[PostgresQuoteRepository]
        J[JpaQuoteRepository]
        C[ClockConfig]
    end
    subgraph Plain Java
        Q[Quote, Property, Coverage]
        E[PremiumCalculator]
        R[QuoteRepository interface]
    end
    S --> E
    S --> Q
    S --> R
    P -.implements.-> R
    P --> J
    C -->|Clock| S
    C -->|Clock| P
    J --> DB[(PostgreSQL)]
```

## Dependency Injection

Production components use constructor injection with `final` dependencies.
The service and repository adapter guard dependencies with
`Objects.requireNonNull`; the filter validates its rate-limit settings.
Some Spring integration tests use field injection.

| Bean                      | Declared by       | Injected into                          |
| ------------------------- | ----------------- | -------------------------------------- |
| `QuoteService`            | `@Service`        | `QuoteController`                      |
| `PremiumCalculator`       | `@Component`      | `QuoteService`                         |
| `PostgresQuoteRepository` | `@Repository`     | `QuoteService` (as `QuoteRepository`)  |
| `JpaQuoteRepository`      | Spring Data       | `PostgresQuoteRepository`              |
| `Clock`                   | `ClockConfig`     | Service, repository adapter, rate-limit filter |

`PostgresQuoteRepository` is marked `@Primary` so it wins if another
`QuoteRepository` implementation is added later.

### Why the `Clock` is a bean

`Quote` decides expiration by asking its clock for the current time.
Injecting the clock lets tests replace it with an adjustable `MutableClock` and
step past the 30-day boundary without waiting.
Quotes loaded from the database receive the same clock through
`QuoteMapper.toDomain(entity, clock)`.

## Business Orchestration

`QuoteService` coordinates the pricing engine, the domain model, and the
repository.

| Operation     | Steps                                                        |
| ------------- | ------------------------------------------------------------ |
| `createQuote` | Build draft → price with `PremiumCalculator` → `generate` → save |
| `getQuote`    | Check cache through proxy; on miss, load by ID or throw      |
| `listQuotes`  | Load all quotes                                              |
| `acceptQuote` | Load → `accept` (domain enforces rules) → save               |
| `rejectQuote` | Load → `reject` (domain enforces rules) → save               |
| `deleteQuote` | Delete or throw `QuoteNotFoundException`                     |

The service never re-implements lifecycle rules.
It asks the domain object to change state and lets the domain reject illegal
transitions.

## Transaction Management

- `QuoteService` is annotated `@Transactional(readOnly = true)` at class
  level, so repository reads run in read-only transactions.
  A proxied `getQuote` cache hit skips the method and its transaction advice.
- Each write method is annotated `@Transactional` and runs as one read-write
  transaction.
- Repository transactions join the service transaction because the default
  propagation is `REQUIRED`.
- Any unchecked exception rolls back the whole operation.
  This covers domain errors, `QuoteNotFoundException`, constraint violations,
  and optimistic-locking conflicts.
- If a caller wraps several service calls in its own transaction, they all
  commit or roll back together.
  `QuoteServiceIntegrationTest` verifies both business and database failures.

`spring.jpa.open-in-view` is disabled, so no transaction or session leaks into
the web layer.

## Quote Cache and Request Rate Limit

`CacheConfig` enables caching around `QuoteService`.
`getQuote` caches by UUID in `quotes`, with synchronized loading per key.
The configured Caffeine cache holds up to 1,000 entries with a ten-minute
write-based expiry.
`listQuotes` is uncached.
Successful accept, reject, and delete calls evict the affected UUID.
Internal calls to `getQuote` bypass the proxy and read the repository.

Cache advice wraps transaction advice so eviction follows commit when the
service boundary owns the transaction.
An existing outer transaction can commit later; this ordering alone does not
provide after-commit eviction for that case.
Cached quotes are shared mutable objects and must be treated as read-only.

`RateLimitFilter` runs before controllers for servlet paths under `/api/`.
Each remote IP gets a token bucket with capacity 20 and refill rate 5 per second.
Exhausted buckets produce HTTP 429 with `Retry-After` and a problem JSON body.
The filter stops the chain, so these requests never reach the quote cache.
Bucket state is synchronized per client and stored in a separate Caffeine
cache, bounded to 10,000 clients with idle expiry.
Both caches live in one JVM and are lost on restart.

## Persistence

| Class                     | Role                                                  |
| ------------------------- | ----------------------------------------------------- |
| `QuoteEntity`             | JPA mapping of the `quotes` table                     |
| `QuoteMapper`             | Converts between `Quote` and `QuoteEntity`            |
| `JpaQuoteRepository`      | Spring Data repository for `QuoteEntity`              |
| `PostgresQuoteRepository` | Implements `QuoteRepository` using the two above      |

Key points:

- The domain stays free of JPA annotations.
- `Quote.restore(...)` rebuilds a quote from stored state without re-running
  creation rules.
- The mapper writes `getStoredStatus()`, never `getStatus()`.
  `EXPIRED` is derived from time, and the database check constraint only allows
  `DRAFT`, `GENERATED`, `ACCEPTED`, and `REJECTED`.
- The schema is owned by Flyway (`db/migration/V1__create_quotes_table.sql`).
  Hibernate only validates it (`ddl-auto: validate`).
- The table enforces the domain invariants again with check constraints, as a
  second line of defense.

### Optimistic Locking

`quotes.version` is mapped with `@Version`.
A new quote has a `null` version, so Spring Data persists it as a new row.
Every update runs `UPDATE ... WHERE id = ? AND version = ?` and increments the
version.
If another transaction updated the row first, no row matches.
Hibernate then raises a stale-state error, which Spring translates into
`OptimisticLockingFailureException`, and the transaction rolls back.

## Exception Handling

| Exception                          | Raised when                                     |
| ---------------------------------- | ----------------------------------------------- |
| `QuoteNotFoundException`           | No quote exists for the requested ID            |
| `IllegalStateException`            | Illegal lifecycle transition or expired quote   |
| `IllegalArgumentException`         | Invalid property, coverage, or premium values   |
| `NullPointerException`             | A required argument is missing                  |
| `OptimisticLockingFailureException`| A concurrent update changed the quote first     |
| `DataIntegrityViolationException`  | A database constraint rejects the data          |

All are unchecked, so each one rolls back its transaction when raised there.
`GlobalExceptionHandler` uses `@RestControllerAdvice` to map missing quotes to
404, lifecycle and optimistic-lock conflicts to 409, and illegal arguments to
422.
Request validation, unreadable JSON, and parameter type errors map to 400.
It does not declare handlers for every exception in the table.
Rate-limit responses are written directly by the filter.
