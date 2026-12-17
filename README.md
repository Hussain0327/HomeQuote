# HomeQuote

A small REST API that gives you a home insurance quote. You send it details
about a house and how much coverage you want, and it works out a yearly and
monthly premium. You can then accept or reject the quote.

I built this to practice structuring a Java backend properly: a domain layer,
a pricing engine, a repository, a service and a controller on top. Quotes are
kept in memory, so they're gone when the app restarts.

## Tech

- Java 21
- Spring Boot 3.5
- Maven
- JUnit 5 and MockMvc for tests

## Running it

You need Java 21 and Maven.

```shell
mvn spring-boot:run
```

The API starts on `http://localhost:8080`.

To run the tests:

```shell
mvn test
```

## Endpoints

| Method   | Path                       | What it does                 |
| -------- | -------------------------- | ---------------------------- |
| `POST`   | `/api/quotes`              | Create and price a new quote |
| `GET`    | `/api/quotes`              | List all quotes              |
| `GET`    | `/api/quotes/{id}`         | Get one quote                |
| `POST`   | `/api/quotes/{id}/accept`  | Accept a quote               |
| `POST`   | `/api/quotes/{id}/reject`  | Reject a quote               |
| `DELETE` | `/api/quotes/{id}`         | Delete a quote               |

### Example

```shell
curl -X POST http://localhost:8080/api/quotes \
  -H "Content-Type: application/json" \
  -d '{
    "propertyValue": 300000,
    "yearBuilt": 2016,
    "squareFootage": 2000,
    "zipCode": "12345",
    "constructionType": "BRICK",
    "roofAge": 5,
    "previousClaims": 0,
    "coverageAmount": 300000,
    "deductible": 1000
  }'
```

You get back something like this:

```json
{
  "id": "862ea9a0-827c-4990-a558-46f24385a66a",
  "basePremium": 1500.00,
  "riskMultiplier": 0.95,
  "annualPremium": 1425.00,
  "monthlyPremium": 118.75,
  "status": "GENERATED",
  "createdAt": "2026-12-17T16:38:10.824615",
  "expiresAt": "2027-01-16T16:38:10.824615"
}
```

`constructionType` can be `WOOD`, `BRICK`, `CONCRETE`, `STEEL` or `MASONRY`.

## How pricing works

The base premium is 0.5% of the coverage amount. That gets multiplied by a
risk multiplier, which is built from these factors:

| Factor                         | Multiplier                  |
| ------------------------------ | --------------------------- |
| House older than 50 years      | 1.25                        |
| Roof older than 20 years       | 1.30                        |
| Each previous claim            | 1.15 (stacks per claim)     |
| Wood construction              | 1.10                        |
| Brick, steel or masonry        | 0.95                        |
| Concrete                       | 0.90                        |
| Deductible of 2,500 or more    | 0.90                        |
| Deductible under 1,000         | 1.10                        |

So the brick house in the example above is 300,000 × 0.5% = 1,500, then
× 0.95 = 1,425 a year.

These numbers are made up for the project, not real insurance rates.

## Quote lifecycle

A quote starts as `DRAFT`, becomes `GENERATED` once it's priced, and then
gets `ACCEPTED` or `REJECTED`. Quotes expire 30 days after they're created,
and an expired quote can't be accepted.

## Errors

Errors come back as JSON with a status and a message:

- `400` when the input is invalid, like a bad ZIP code or a missing field
- `404` when the quote doesn't exist
- `409` when the action isn't allowed, like accepting a quote twice

## Project layout

```text
src/main/java/com/homequote/
├── domain/       Property, Coverage, Quote and their enums
├── engine/       PremiumCalculator and RiskFactor
├── repository/   QuoteRepository and the in-memory version
├── service/      QuoteService
├── dto/          Request and response bodies
├── controller/   QuoteController
└── exception/    Error handling
```

## Things I'd still change

- Add authentication. Right now anyone can list every quote.
- Swap the in-memory store for a real database.
- Make quotes safe to accept or reject from two requests at once.
- Version the API under `/api/v1`.
- The minimum coverage of 10,000 is a placeholder I picked, not a real rule.

The code follows the Google Java Style Guide and is formatted with
google-java-format.
