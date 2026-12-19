# HomeQuote

A home insurance quoting platform built with Java 21 and Spring Boot. HomeQuote calculates risk-adjusted insurance premiums based on property characteristics, coverage requirements, deductibles, and claims history.

## Features

- Risk-based insurance premium calculations
- Property and coverage validation
- Quote lifecycle management
- Automatic quote expiration after 30 days
- Precision monetary calculations using BigDecimal
- Immutable domain records
- Parameterized and property-based testing
- Automated code coverage reporting

## Technology Stack

| Category               | Technology           |
| ---------------------- | -------------------- |
| Language               | Java 21              |
| Framework              | Spring Boot 4.2.1    |
| Build Tool             | Maven                |
| Unit Testing           | JUnit Jupiter        |
| Property-Based Testing | jqwik                |
| Code Coverage          | JaCoCo               |
| Monitoring             | Spring Boot Actuator |

## Architecture

HomeQuote separates domain models from pricing logic, allowing business rules to be tested independently of Spring Boot.

### Project Structure

```text
homequote/
├── src/
│   ├── main/
│   │   ├── java/com/hussain/homequote/
│   │   │   ├── HomequoteApplication.java
│   │   │   ├── domain/
│   │   │   │   ├── ConstructionType.java
│   │   │   │   ├── Coverage.java
│   │   │   │   ├── Property.java
│   │   │   │   ├── Quote.java
│   │   │   │   └── QuoteStatus.java
│   │   │   └── engine/
│   │   │       ├── PremiumCalculator.java
│   │   │       └── RiskFactor.java
│   │   └── resources/
│   │       └── application.yaml
│   └── test/
│       └── java/com/hussain/homequote/
│           ├── domain/
│           └── engine/
├── .mvn/
├── .gitignore
├── mvnw
├── mvnw.cmd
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

## Pricing Engine

The pricing engine calculates premiums using a base rate and multiplicative risk adjustments.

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

Monetary calculations use BigDecimal with HALF_UP rounding to two decimal places. Intermediate risk multipliers retain their precision.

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
- Git

The Maven Wrapper is included in the repository.

### Clone the Repository

```bash
git clone https://github.com/Hussain0327/HomeQuote.git
cd HomeQuote
```

### Build the Application

```bash
./mvnw clean install
```

### Run the Application

```bash
./mvnw spring-boot:run
```

The application runs on the default Spring Boot port:

```text
http://localhost:8080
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

HomeQuote combines deterministic unit tests, parameterized tests, and randomized property-based testing.

| Tool                      | Purpose                                           |
| ------------------------- | ------------------------------------------------- |
| JUnit Jupiter             | Unit testing and assertions                       |
| JUnit Parameterized Tests | Boundary and edge-case validation                 |
| jqwik                     | Randomized input generation and invariant testing |
| JaCoCo                    | Instruction, line, method, and branch coverage    |

### Run All Tests

```bash
./mvnw test
```

### Run a Specific Test Class

```bash
./mvnw test -Dtest=PropertyTest
```

### Generate Coverage Report

```bash
./mvnw clean verify
```

The coverage report is generated at:

```text
target/site/jacoco/index.html
```

Open the report on macOS:

```bash
open target/site/jacoco/index.html
```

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

- [ ] Repository interfaces
- [ ] In-memory persistence
- [ ] Service layer
- [ ] REST API endpoints
- [ ] Request and response DTOs
- [ ] Global exception handling
- [ ] API documentation with OpenAPI

### Database and Security

- [ ] PostgreSQL integration
- [ ] Spring Data JPA
- [ ] Flyway database migrations
- [ ] Transaction management
- [ ] Database indexing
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
- [ ] GitHub Actions CI/CD
- [ ] Testcontainers integration testing
- [ ] Structured logging
- [ ] Metrics and observability
- [ ] Cloud deployment

## Disclaimer

HomeQuote is an educational software engineering project. All pricing formulas, risk multipliers, and underwriting rules are illustrative and have not been actuarially validated.

## Author

**Raja Hussain**

[GitHub](https://github.com/Hussain0327) | [LinkedIn](https://www.linkedin.com/in/raja-hussain/)
