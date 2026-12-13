# Automated Credit Card Origination System

A Spring Boot REST API that takes a credit card application, decides instantly whether to approve or reject it, issues a virtual card for approved applications, and lets the customer activate the card with a 4-digit PIN.

**Team The Catalysts:** Nithin, Sahithi, Jahnavi

## Tech stack

Java 17, Spring Boot 4.2.0, Maven, Spring Data JPA, PostgreSQL (H2 for local runs and tests), Jakarta Bean Validation, BCrypt (`spring-security-crypto`), springdoc OpenAPI / Swagger UI, JUnit 5 and Mockito.

## How to run

**Quick start (no database needed)** uses an in-memory H2 database:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

**With PostgreSQL** needs a database named `card_origination`. Set the connection through environment variables:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/card_origination
export DB_USERNAME=postgres
export DB_PASSWORD=your_password
./mvnw spring-boot:run
```

The app listens on **http://localhost:8081**.
Swagger UI: **http://localhost:8081/swagger-ui.html**

## API

| Method | Path | Description | Success |
|--------|------|-------------|---------|
| POST | `/api/applications` | Submit an application. It is decided immediately. | 201 |
| POST | `/api/cards/{cardId}/activate` | Activate a card with a 4-digit PIN. | 200 |

### Submit an application

```json
{
  "applicantName": "Asha Rao",
  "email": "asha@example.com",
  "nationalId": "ID123456",
  "annualIncome": 90000,
  "creditScore": 750
}
```

Response (approved):

```json
{
  "applicationId": 1,
  "status": "APPROVED",
  "cardId": 10,
  "cardTier": "PREMIUM",
  "creditLimit": 10000
}
```

A rejected application also returns **201**, with `"status": "REJECTED"` and a `rejectionReason`.

### Activate a card

```json
{ "pin": "1234" }
```

Response: `{"message": "Card activated successfully"}`

## Business rules

- **Reject** if the credit score is below **600** or the annual income is below **20,000**. The response explains why.
- **Approve** otherwise and issue a virtual card:
  - **PREMIUM**: annual income of **80,000 or more**, credit limit **10,000**
  - **STANDARD**: everything else that is approved, credit limit **3,000**
- A national ID that already has an **APPROVED** application cannot apply again (409).
- The PIN must be exactly 4 digits