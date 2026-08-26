# Deli

Deli is a modular Spring Boot takeout service built as a hands-on Java backend project.

## Current Features

- Health check REST endpoint
- Category creation endpoint
- Unified API response model
- Request validation and global validation error handling
- MockMvc integration tests
- Thread-safe in-memory category storage

## Project Structure

```text
takeout-common   Shared response types
takeout-model    DTO and view models
takeout-server   Spring Boot application and business logic
```

## Tech Stack

- Java 21
- Spring Boot 3.4
- Maven multi-module build
- Jakarta Bean Validation
- JUnit 5 and MockMvc

## Build And Test

From the repository root:

```powershell
mvn -B clean test
```

## Run Locally

```powershell
mvn -B install
mvn -pl takeout-server spring-boot:run
```

The service listens on `http://localhost:8080` by default.

Health check:

```text
GET /api/health
```

Create a category:

```text
POST /api/categories
Content-Type: application/json

{
  "name": "Hot Deals",
  "sort": 10
}
```
