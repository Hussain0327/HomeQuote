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

## Features

- Risk-based insurance premium calculations
- Property and coverage validation
- Quote lifecycle management with automatic 30-day expiration
- Precision monetary calculations using `BigDecimal`
- PostgreSQL persistence with Spring Data JPA and Flyway migrations
- Optimistic locking to reject conflicting concurrent updates
- Transactional service layer with explicit not-found and lifecycle errors
- Injectable `Clock` for deterministic time-based behavior
- Parameterized, property-based, mock-based, and database integration tests
- Enforced per-package coverage targets and GitHub Actions CI

## Technology Stack

| Category               | Technology                 |
| ---------------------- | -------------------------- |
| Language               | Java 21                    |
| Framework              | Spring Boot 4.2.1          |
| Build Tool             | Maven (wrapper included)   |
| Database               | PostgreSQL                 |
| Persistence            | Spring Data JPA, Hibernate |
| Migrations             | Flyway                     |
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
    S[QuoteService] --> E[PremiumCalculator]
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
│   ├── PROGRESS.md
│   └── TESTING.md
├── src/
│   ├── main/
│   │   ├── java/com/hussain/homequote/
│   │   │   ├── HomequoteApplication.java
│   │   │   ├── config/        ClockConfig
│   │   │   ├── domain/        ConstructionType, Coverage, Property, Quote, QuoteStatus
│   │   │   ├── engine/        PremiumCalculator, RiskFactor
│   │   │   ├── exception/     QuoteNotFoundException
│   │   │   ├── persistence/   JpaQuoteRepository, PostgresQuoteRepository,
│   │   │   │                  QuoteEntity, QuoteMapper
│   │   │   ├── repository/    QuoteRepository
│   │   │   └── service/       QuoteService
│   │   └── resources/
│   │       ├── application.yaml
│   │       └── db/migration/V1__create_quotes_table.sql
│   └── test/
│       ├── java/com/hussain/homequote/
│       │   ├── domain/  engine/  persistence/  service/  testsupport/
│       └── resources/application-test.yml
├── mvnw
├── pom.xml
└── README.md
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

## Getting Started

### Prerequisites

- Java 21
- PostgreSQL 15 or later, running locally (for example, Postgres.app)
- Git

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

The application runs on `http://localhost:8080`.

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
- [ ] REST API endpoints
- [ ] Request and response DTOs
- [ ] Global exception handling
- [ ] API documentation with OpenAPI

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
- [ ] Token bucket rate limiting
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
