# HomeQuote

A home insurance quoting platform built with Java 21 and Spring Boot.
HomeQuote calculates risk-adjusted premiums from property characteristics,
coverage requirements, deductibles, and claims history, and stores quotes in
PostgreSQL with optimistic locking.

## Documentation

| Document                                   | Contents                                          |
| ------------------------------------------ | ------------------------------------------------- |
| [Architecture](docs/ARCHITECTURE.md)       | Layers, dependency injection, transactions        |
| [Testing](docs/TESTING.md)                 | Strategy, test inventory, database setup, CI      |
| [Progress](docs/PROGRESS.md)               | Phase status, decisions, known issues, next steps |

Start with [Java learning notes: caching and rate limiting][java-learning]
for the 2026-12-22 changes, worked examples, and tests to study.

[java-learning]: docs/JAVA_LEARNING_2026-12-22.md

## Features

- Web dashboard for creating, accepting, rejecting, and deleting quotes
- REST API with request validation and problem-details error responses
- Risk-based insurance premium calculations
- Property and coverage validation
- Quote lifecycle management with automatic 30-day expiration
- Precision monetary calculations using `BigDecimal`
- PostgreSQL persistence with Spring Data JPA and Flyway migrations
- Optimistic locking to reject conflicting concurrent updates
- Transactional service layer with explicit not-found and lifecycle errors
- Injectable `Clock` for deterministic time-based behavior
- Caffeine quote caching with eviction after successful service writes
- Per-client-IP token-bucket rate limiting for API requests
- Parameterized, property-based, mock-based, and database integration tests
- Enforced per-package coverage targets and GitHub Actions CI

## Technology Stack

| Category               | Technology                 |
| ---------------------- | -------------------------- |
| Language               | Java 21                    |
| Framework              | Spring Boot 4.2.1          |
| Build Tool             | Maven (wrapper included)   |
| Frontend               | TypeScript, HTML, CSS      |
| Database               | PostgreSQL                 |
| Persistence            | Spring Data JPA, Hibernate |
| Migrations             | Flyway                     |
| Caching                | Spring Cache, Caffeine     |
| Unit Testing           | JUnit Jupiter, AssertJ     |
| Mocking                | Mockito                    |
| Property-Based Testing | jqwik                      |
| Code Coverage          | JaCoCo                     |
| Continuous Integration | GitHub Actions             |
| Monitoring             | Spring Boot Actuator       |

## Architecture

The domain model and pricing engine are plain Java with no Spring dependency.
The service layer orchestrates them inside transactions, and the persistence
layer maps domain objects to JPA entities.
See [Architecture](docs/ARCHITECTURE.md) for details.

```mermaid
flowchart LR
    UI[Dashboard] --> F[RateLimitFilter]
    F --> C[QuoteController]
    C --> S[QuoteService]
    S --> E[PremiumCalculator]
    S --> D[Quote domain]
    S --> R[QuoteRepository]
    R -.implemented by.-> P[PostgresQuoteRepository]
    P --> M[QuoteMapper]
    P --> J[JpaQuoteRepository]
    J --> DB[(PostgreSQL)]
```

### Project Structure

```text
HomeQuote/
├── .github/workflows/ci.yml
├── docs/
│   ├── ARCHITECTURE.md
│   ├── JAVA_LEARNING_2026-12-22.md
│   ├── PROGRESS.md
│   └── TESTING.md
├── src/
│   ├── main/
│   │   ├── java/com/hussain/homequote/
│   │   │   ├── HomequoteApplication.java
│   │   │   ├── config/        ClockConfig, CacheConfig, RateLimitFilter
│   │   │   ├── controller/    QuoteController
│   │   │   ├── dto/           QuoteRequest, QuoteResponse
│   │   │   ├── domain/        ConstructionType, Coverage, Property, Quote, QuoteStatus
│   │   │   ├── engine/        PremiumCalculator, RiskFactor
│   │   │   ├── exception/     QuoteNotFoundException, GlobalExceptionHandler
│   │   │   ├── persistence/   JpaQuoteRepository, PostgresQuoteRepository,
│   │   │   │                  QuoteEntity, QuoteMapper
│   │   │   ├── repository/    QuoteRepository
│   │   │   └── service/       QuoteService
│   │   ├── resources/
│   │   │   ├── application.yaml
│   │   │   ├── db/migration/V1__create_quotes_table.sql
│   │   │   └── static/        index.html, styles.css, app.js (compiled)
│   │   └── typescript/app.ts
│   └── test/
│       ├── java/com/hussain/homequote/
│       │   ├── config/  domain/  engine/  persistence/  service/  testsupport/
│       └── resources/application-test.yml
├── mvnw
├── package.json
├── pom.xml
├── README.md
└── tsconfig.json
```

## Domain Model

| Component         | Responsibility                                      |
| ----------------- | --------------------------------------------------- |
| Property          | Property characteristics and validation             |
| Coverage          | Coverage amount and deductible constraints          |
| Quote             | Quote identity, premiums, expiration, and lifecycle |
| QuoteStatus       | Permitted lifecycle states                          |
| ConstructionType  | Supported construction materials                    |
| RiskFactor        | Risk adjustment multipliers                         |
| PremiumCalculator | Premium calculation and risk assessment             |

## Quote Lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> GENERATED
    DRAFT --> EXPIRED
    GENERATED --> ACCEPTED
    GENERATED --> REJECTED
    GENERATED --> EXPIRED
    ACCEPTED --> [*]
    REJECTED --> [*]
    EXPIRED --> [*]
```

### Business Rules

- Every quote receives a unique UUID.
- New quotes begin in the DRAFT state.
- Only draft quotes can be generated.
- Only generated quotes can be accepted or rejected.
- Active quotes expire 30 days after creation.
- Terminal states cannot be modified.
- Deductibles must be lower than coverage amounts.
- Roof age cannot exceed property age.
- Previous claims must be between 0 and 100.

`EXPIRED` is derived from the clock and never stored.
The database keeps the underlying `DRAFT` or `GENERATED` status.

## Pricing Engine

The pricing engine calculates premiums using a base rate and multiplicative
risk adjustments.

### Base Premium

```text
Base Premium = Coverage Amount × 0.005
```

### Risk Factors

| Risk Factor     | Condition             | Multiplier |
| --------------- | --------------------- | ---------- |
| Property Age    | ≥ 50 years            | 1.25       |
| Roof Age        | ≥ 20 years            | 1.30       |
| Previous Claims | Per claim             | 1.15       |
| Wood            | Construction material | 1.10       |
| Brick           | Construction material | 0.95       |
| Concrete        | Construction material | 0.90       |
| Steel           | Construction material | 0.95       |
| Masonry         | Construction material | 0.95       |
| High Deductible | ≥ $2,500              | 0.90       |
| Low Deductible  | ≤ $1,000              | 1.10       |

### Premium Calculation

```text
Claims Factor = 1.15 ^ Previous Claims

Total Risk Multiplier =
    Property Age Factor
    × Roof Age Factor
    × Construction Factor
    × Claims Factor
    × Deductible Factor

Annual Premium = Base Premium × Total Risk Multiplier

Monthly Premium = Annual Premium / 12
```

Monetary calculations use `BigDecimal` with HALF_UP rounding to two decimal
places.
Intermediate risk multipliers retain their precision.

### Example Calculation

| Input           | Value    |
| --------------- | -------- |
| Property Value  | $500,000 |
| Coverage Amount | $300,000 |
| Deductible      | $2,500   |
| Property Age    | 30 years |
| Roof Age        | 10 years |
| Construction    | Brick    |
| Previous Claims | 1        |

| Calculation     | Result    |
| --------------- | --------- |
| Base Premium    | $1,500.00 |
| Risk Multiplier | 0.98325   |
| Annual Premium  | $1,474.88 |
| Monthly Premium | $122.91   |

## REST API

| Method   | Path                      | Action                             |
| -------- | ------------------------- | ---------------------------------- |
| `POST`   | `/api/quotes`             | Price and save a quote             |
| `GET`    | `/api/quotes`             | List all quotes                    |
| `GET`    | `/api/quotes/{id}`        | Get one quote                      |
| `POST`   | `/api/quotes/{id}/accept` | Accept a generated, unexpired quote |
| `POST`   | `/api/quotes/{id}/reject` | Reject a generated, unexpired quote |
| `DELETE` | `/api/quotes/{id}`        | Delete a quote                     |

```bash
curl -X POST http://localhost:8080/api/quotes \
  -H 'Content-Type: application/json' \
  -d '{
    "propertyValue": 500000,
    "yearBuilt": 1996,
    "squareFootage": 2500,
    "zipCode": "07060",
    "constructionType": "BRICK",
    "roofAge": 10,
    "previousClaims": 1,
    "coverageAmount": 300000,
    "deductible": 2500
  }'
```

### Rate Limiting and Caching

Each client IP can burst 20 API requests, then gets 5 more per second.
Requests over the limit receive HTTP 429 with a `Retry-After` header.
Single-quote reads are cached for up to 10 minutes and evicted when the quote
is accepted, rejected, or deleted through the service.

Change these settings in `application.yaml` under `homequote.rate-limit` and
`spring.cache`.
Both features keep their state in memory, so instances do not share it.
Behind a reverse proxy, configure trusted forwarded headers first; otherwise
all clients share the proxy's limit.

## Getting Started

### Prerequisites

- Java 21
- PostgreSQL 15 or later, running locally (for example, Postgres.app)
- Git
- Node.js and npm, only to change the dashboard TypeScript

The Maven Wrapper is included in the repository.

### Clone the Repository

```bash
git clone https://github.com/Hussain0327/HomeQuote.git
cd HomeQuote
```

### Create the Databases

```bash
createdb homequote        # application database
createdb homequote_test   # isolated database for integration tests
```

Flyway creates the schema in each database on startup.

### Configure the Connection

The defaults in `application.yaml` connect to `127.0.0.1:5432`.
Override them with environment variables when needed.

| Variable      | Default                                             |
| ------------- | --------------------------------------------------- |
| `DB_URL`      | `jdbc:postgresql://127.0.0.1:5432/homequote`        |
| `DB_USERNAME` | `hussain`                                           |
| `DB_PASSWORD` | empty                                               |
| `TEST_DB_URL` | `jdbc:postgresql://127.0.0.1:5432/homequote_test`   |

### Build the Application

```bash
./mvnw clean verify
```

### Run the Application

```bash
./mvnw spring-boot:run
```

Open `http://localhost:8080` to use the dashboard.

### Change the Dashboard

The compiled `app.js` is committed, so running the application needs no Node.js.
After editing `src/main/typescript/app.ts`, recompile it:

```bash
npm ci
npx tsc
```

### Health Check

```bash
curl http://localhost:8080/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

## Testing

HomeQuote combines deterministic unit tests, parameterized tests, randomized
property-based tests, Mockito unit tests, and PostgreSQL integration tests.
See [Testing](docs/TESTING.md) for the full inventory.

| Tool                      | Purpose                                               |
| ------------------------- | ----------------------------------------------------- |
| JUnit Parameterized Tests | Deterministic scenarios and boundary conditions       |
| jqwik                     | Randomized input generation and invariant testing     |
| Mockito                   | Isolating the service from the database               |
| PostgreSQL integration    | CRUD, transactions, rollback, and optimistic locking  |
| JaCoCo                    | Per-package line and branch coverage targets          |
| GitHub Actions            | Runs `./mvnw verify` on every push and pull request   |

### Run All Tests

```bash
./mvnw test
```

Integration tests need the `homequote_test` database.

### Run a Specific Test Class

```bash
./mvnw test -Dtest=QuoteServiceIntegrationTest
```

### Coverage Report and Checks

```bash
./mvnw clean verify
open target/site/jacoco/index.html
```

The build fails if a package falls below its coverage target.

## Roadmap

### Domain and Pricing

- [x] Property and coverage models
- [x] Domain validation
- [x] Quote lifecycle management
- [x] Risk assessment engine
- [x] Premium calculations
- [x] Property-based testing setup
- [x] Code coverage reporting

### Backend Engineering

- [x] Repository interfaces
- [ ] In-memory persistence
- [x] Service layer
- [x] REST API endpoints
- [x] Request and response DTOs
- [x] Global exception handling
- [ ] API documentation with OpenAPI

### Frontend

- [x] TypeScript quote dashboard
- [x] Responsive layout

### Database and Security

- [x] PostgreSQL integration
- [x] Spring Data JPA
- [x] Flyway database migrations
- [x] Transaction management
- [x] Database indexing
- [x] Optimistic locking
- [ ] Spring Security
- [ ] Authentication and authorization
- [ ] Quote ownership enforcement

### Infrastructure and Performance

- [ ] API gateway
- [ ] Reverse proxy and request routing
- [x] Token bucket rate limiting (in memory, per client IP)
- [x] In-memory quote caching
- [ ] Redis caching
- [ ] Load balancing
- [ ] Circuit breakers
- [ ] Concurrent request processing
- [ ] Performance benchmarking

### DevOps and Reliability

- [ ] Docker containerization
- [ ] Docker Compose
- [x] GitHub Actions CI
- [ ] Continuous deployment
- [x] PostgreSQL integration testing (native, no Docker)
- [x] Enforced coverage thresholds
- [ ] Structured logging
- [ ] Metrics and observability
- [ ] Cloud deployment

## Disclaimer

HomeQuote is an educational software engineering project.
All pricing formulas, risk multipliers, and underwriting rules are illustrative
and have not been actuarially validated.

## Author

**Raja Hussain**

[GitHub](https://github.com/Hussain0327) |
[LinkedIn](https://www.linkedin.com/in/raja-hussain/)
