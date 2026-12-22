# Progress

Last updated: 2026-12-22 (Java backend).

## Summary

| Phase | Scope                                   | Status      |
| ----- | --------------------------------------- | ----------- |
| 1     | Domain model and validation             | Done        |
| 2     | Pricing engine                          | Done        |
| 3     | PostgreSQL persistence                  | Done        |
| 4     | Service layer and transactions          | Done        |
| —     | Testing, coverage, and CI               | Done        |
| 5     | REST API, DTOs, and HTTP error handling  | Implemented |
| 6     | In-memory caching and rate limiting     | Working tree |

The previously recorded 178-test and coverage results are from 2026-12-19.
They are not verification of the latest changes.
See [Testing](TESTING.md) for the current inventory and verification limits.
Remote CI status was not checked during this documentation update.

## Java Learning Update: 2026-12-22

The [learning guide](JAVA_LEARNING_2026-12-22.md) walks through today's
uncommitted Java changes with request traces, token arithmetic, and test lessons.

* `CacheConfig` enables caching and orders it around transaction advice.
* `QuoteService.getQuote` caches by UUID; accept, reject, and delete evict.
  Internal service reads bypass caching when deciding lifecycle changes.
* `RateLimitFilter` uses synchronized token buckets per remote IP.
  API requests over the limit get HTTP 429 and `Retry-After`.
* Five filter tests and six cache tests exercise the new behavior.
* `QuoteStatusTest` now distinguishes enum constant names from display labels.

The central lessons are proxy interception, transaction boundaries, shared
mutable objects, per-object synchronization, and separate clock/ticker roles.
Both caches remain local to one process; Redis is still future work.

## Phase 1: Domain Model

- `Property` and `Coverage` records validate all inputs on construction.
- `Quote` manages identity, premiums, and the
  `DRAFT → GENERATED → ACCEPTED/REJECTED` lifecycle.
- Quotes expire 30 days after creation.
  `EXPIRED` is derived from the clock and is never stored.
- `Quote.restore(...)`, `getStoredStatus()`, and `getVersion()` support
  persistence.

## Phase 2: Pricing Engine

- `PremiumCalculator` computes the base premium, the combined risk multiplier,
  and the annual premium.
- `RiskFactor` holds the multipliers.
- Money uses `BigDecimal` with HALF_UP rounding to cents.

## Phase 3: Persistence

- Spring Data JPA, the PostgreSQL driver, and Flyway are integrated.
- `V1__create_quotes_table.sql` defines the `quotes` table with check
  constraints, indexes, and a `version` column.
- `QuoteEntity`, `QuoteMapper`, `JpaQuoteRepository`, and
  `PostgresQuoteRepository` implement the `QuoteRepository` port.
- Optimistic locking rejects stale updates.

## Phase 4: Service Layer

- `QuoteService` orchestrates pricing, lifecycle changes, and persistence.
- Reads are read-only transactions, and writes are single read-write
  transactions.
- `QuoteNotFoundException` signals missing quotes.
- `ClockConfig` provides an injectable `Clock` for deterministic expiry.

## Testing Phase

- Wrote the previously empty `CoverageTest`, `QuoteTest`, and
  `PremiumCalculatorTest`, and added `QuoteStatusTest`.
- Added `QuoteMapperTest`, `PostgresQuoteRepositoryTest`, `QuoteServiceTest`,
  and `QuoteServiceIntegrationTest`.
- Set up an isolated `homequote_test` database through a `test` profile.
- Enforced per-package JaCoCo coverage targets in `pom.xml`.
- Added the GitHub Actions workflow with native PostgreSQL.

See [Testing](TESTING.md) for the inventory and coverage numbers.

## Decisions

| Decision                                         | Reason                                                   |
| ------------------------------------------------ | -------------------------------------------------------- |
| Keep the domain free of Spring and JPA           | Business rules stay testable without a container         |
| Map through `QuoteMapper` instead of annotating `Quote` | Persistence concerns stay out of the domain        |
| Store the underlying status, derive `EXPIRED`    | Expiry depends on time, not on a write                   |
| Optimistic locking with `@Version`               | Conflicting decisions fail instead of overwriting        |
| Flyway owns the schema, Hibernate only validates | Schema changes are explicit and versioned                |
| Inject `Clock`                                   | Deterministic expiry in tests                            |
| Native PostgreSQL, no Docker                     | Lighter on the development machine; the runner already has PostgreSQL |
| Separate `homequote_test` database               | Tests never touch application data                       |

## Known Issues

- **Very small coverage amounts cannot be priced.**
  Coverage below $1.00 rounds the base premium to $0.00, and `createQuote`
  then fails because premiums must be positive.
  A minimum coverage amount would remove the edge case.
- **Cache consistency has boundaries.**
  Direct repository writes bypass eviction, and outer transactions can commit
  after service-level eviction.
  Cached objects are shared and must be treated as read-only.
- **Rate limits are local to one process and observed IP.**
  Multiple instances do not share buckets; clients behind a common address
  may share one limit.
- **`InMemoryQuoteRepository` is an empty stub.**
  Either implement it or delete it.
- **The concurrency test usually resolves by ordering.**
  In most runs the losing thread sees the quote already decided and fails with
  `IllegalStateException`.
  The version-conflict path is covered deterministically in
  `PostgresQuoteRepositoryTest`.

## Next Steps

1. Run the focused Java tests and full coverage gate in a writable Maven
   environment with the isolated PostgreSQL test database.
1. Add coverage for cache TTL, concurrent requests, and outer-transaction
   cache behavior.
1. Add OpenAPI documentation.
1. Add Spring Security and quote ownership.
1. Evaluate shared caching and rate-limit state before using multiple instances.

## Commit History

| Date       | Commit    | Change                                                |
| ---------- | --------- | ----------------------------------------------------- |
| 2026-12-19 | `2d64cd3` | Initialize Spring Boot project and scaffold packages  |
| 2026-12-19 | `fa46f27` | Property and coverage records with validation         |
| 2026-12-19 | `a35aff2` | Domain models and quote lifecycle                     |
| 2026-12-19 | `6291bfc` | Risk-based premium calculation engine                 |
| 2026-12-19 | `cf441e6` | Architecture, pricing, and setup documentation        |
| 2026-12-19 | `eb2df47` | Spring Data JPA, PostgreSQL, and Flyway               |
| 2026-12-19 | `5e1e983` | `quotes` table with constraints and indexes           |
| 2026-12-19 | `b2ddedd` | PostgreSQL persistence with optimistic locking        |
| 2026-12-19 | `fbc7f84` | Service layer, Clock injection, tests, coverage, CI, docs |
| 2026-12-20 | `bad5192` | Java REST API, DTOs, and global exception handling     |
| 2026-12-22 | uncommitted | Java quote cache, rate-limit filter, and tests      |
