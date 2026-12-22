# Testing

HomeQuote tests behavior at every layer, from pure domain rules to concurrent
database updates.
The goal is meaningful assertions, not inflated coverage numbers.

## Strategy

| Tool                      | Purpose                                              |
| ------------------------- | ---------------------------------------------------- |
| JUnit parameterized tests | Deterministic scenarios and boundary conditions      |
| jqwik                     | Randomized property-based testing of invariants      |
| Mockito                   | Isolating the service from the database              |
| PostgreSQL integration    | CRUD, transactions, rollback, optimistic locking     |
| JaCoCo                    | Per-package coverage targets enforced in the build   |
| GitHub Actions            | Runs everything on every push and pull request       |

```mermaid
flowchart TD
    A[GitHub Actions] --> B[Maven Verify]
    B --> C[JUnit Parameterized Tests]
    B --> D[jqwik Property Tests]
    B --> E[Mockito Unit Tests]
    B --> F[PostgreSQL Integration Tests]
    C --> G[JaCoCo Coverage]
    D --> G
    E --> G
    F --> G
    G --> H{Coverage Checks}
    H -->|Pass| I[Successful Build]
    H -->|Fail| J[Failed Build]
```

## Test Inventory

| Phase | Test class                    | Kind                    | What it protects                                       |
| ----- | ----------------------------- | ----------------------- | ------------------------------------------------------ |
| 1     | `PropertyTest`                | Parameterized, jqwik    | Property validation and boundaries                     |
| 1     | `CoverageTest`                | Parameterized, jqwik    | Coverage and deductible constraints                    |
| 1     | `QuoteTest`                   | Parameterized, jqwik    | Lifecycle, expiry boundary, illegal transitions, restore |
| 1     | `QuoteStatusTest`             | Parameterized           | Enum names, display names, and terminal states          |
| 2     | `PremiumCalculatorTest`       | Parameterized, jqwik    | Every risk factor and boundary, rounding, consistency  |
| 3     | `QuoteMapperTest`             | Unit, jqwik             | Lossless domain-to-entity round trip                   |
| 3     | `PostgresQuoteRepositoryTest` | PostgreSQL integration  | CRUD, versioning, stale-update rejection               |
| 4     | `QuoteServiceTest`            | Mockito                 | Orchestration and exceptions in isolation              |
| 4     | `QuoteServiceIntegrationTest` | PostgreSQL integration  | Transactions, rollback, expiry, concurrent decisions   |
| 6     | `QuoteServiceCacheTest`       | Spring and PostgreSQL   | Cache reuse, write eviction, fresh decisions, domain expiry |
| 6     | `RateLimitFilterTest`         | Servlet mocks           | Burst limit, refill, capacity ceiling, client and path isolation |
| —     | `HomequoteApplicationTests`   | Spring context          | The application context starts                         |

The earlier 178-test count predates the 2026-12-22 additions.
Use the current Maven test summary for the suite total.

### Learning from the 2026-12-22 Java Tests

Read the [Java learning notes](JAVA_LEARNING_2026-12-22.md) alongside the tests.

* `RateLimitFilterTest` has five tests using a directly constructed filter,
  servlet mocks, and `MutableClock`.
  Its small bucket makes fractional refill and `Retry-After` easy to calculate.
  The helper verifies whether the filter chain was reached.
* `QuoteServiceCacheTest` has six tests using the Spring-managed service.
  A plain service instance would not exercise annotation-based caching.
  One test removes database rows after caching a quote, then reads it again
  to demonstrate cache reuse.
  Others exercise eviction, current database state for decisions, and expiry.
* `QuoteStatusTest` now expects the enum constant name from `toString()` and
  the human-readable label from `getDisplayName()`.
  It does not test the HTTP JSON representation.

Advancing `MutableClock` tests token refill and quote expiry.
It does not advance Caffeine's ticker or establish cache TTL behavior.
The new tests also do not cover concurrent cache loading, concurrent token
consumption, or eviction timing with an outer transaction.

### Notable Scenarios

- **Expiry boundary.**
  A quote is active one nanosecond before `expiresAt` and expired exactly at
  it.
- **Stored versus derived status.**
  An expired quote is saved as `GENERATED`, never `EXPIRED`.
- **Stale update.**
  Two copies of a quote load at version 0.
  The first save succeeds, and the second fails with
  `OptimisticLockingFailureException`.
- **Database failure rollback.**
  A quote created inside an outer transaction disappears when a later
  statement in that transaction violates a check constraint.
- **Business failure rollback.**
  Create, accept, then an illegal reject in one transaction leaves no rows.
- **Concurrent accept and reject.**
  Two threads decide the same quote at once, repeated five times.
  Exactly one wins, and the stored state matches the winner.

## Test Support

- `testsupport/MutableClock` is a UTC clock that tests can set or advance.
- `QuoteServiceIntegrationTest` replaces the application clock with a
  `@Primary` `MutableClock` bean.
- Integration tests empty the `quotes` table before each test.
- Integration tests use microsecond-aligned instants because PostgreSQL stores
  timestamps with microsecond precision.

## Test Database

Integration tests run against a separate `homequote_test` database, selected
by the `test` Spring profile (`src/test/resources/application-test.yml`).
Flyway migrates it on startup.

```bash
createdb homequote_test
```

| Variable      | Default                                           |
| ------------- | ------------------------------------------------- |
| `TEST_DB_URL` | `jdbc:postgresql://127.0.0.1:5432/homequote_test` |
| `DB_USERNAME` | `hussain`                                         |
| `DB_PASSWORD` | empty                                             |

PostgreSQL runs natively, both locally and in CI.
There is no Docker or Testcontainers dependency.

## Running Tests

```bash
./mvnw test                                   # all tests
./mvnw test -Dtest=QuoteTest                  # one class
./mvnw clean verify                           # tests plus coverage checks
open target/site/jacoco/index.html            # coverage report
```

Focused tests for the latest Java changes:

```bash
./mvnw test -Dtest=RateLimitFilterTest,QuoteStatusTest
./mvnw test -Dtest=QuoteServiceCacheTest
```

The first command needs no database.
The second clears the `quotes` table through the test profile; confirm it
targets the isolated test database before running it.

Documentation verification on 2026-12-22 attempted the first command with
Maven's `-o` option.
Maven stopped before running tests because the sandbox could not open a lock
file under `~/.m2/repository/.locks`.
Cache integration tests and the full coverage gate were not run in that pass.

## Coverage Targets

The `coverage-check` execution in `pom.xml` fails the build when a package
falls below its target.

| Package       | Line target | Branch target | Dec. 19 line | Dec. 19 branch |
| ------------- | ----------: | ------------: | -----------: | -------------: |
| `domain`      |         95% |           95% |        98.4% |           100% |
| `engine`      |        100% |          100% |         100% |           100% |
| `persistence` |         90% |           85% |         100% |           100% |
| `service`     |         95% |           90% |         100% |           100% |

These are project goals, not industry requirements.
The measured columns are the previously recorded 2026-12-19 snapshot.
They do not establish coverage for today's working tree.
The current `pom.xml` has no package coverage rule for `config`.

## Continuous Integration

`.github/workflows/ci.yml` runs on every push and pull request:

1. Check out the code and set up Temurin Java 21 with a Maven cache.
2. Start the PostgreSQL server preinstalled on the Ubuntu runner.
3. Create the `homequote` user and the `homequote_test` database.
4. Run `./mvnw --batch-mode verify`.
5. Upload the JaCoCo report as the `jacoco-report` artifact.
