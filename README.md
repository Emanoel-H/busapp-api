# 🚌 busapp-api

[![CI](https://github.com/Emanoel-H/busapp-api/actions/workflows/ci.yml/badge.svg)](https://github.com/Emanoel-H/busapp-api/actions/workflows/ci.yml)

A RESTful API for bus ticket management built with Spring Boot. It is the REST evolution of [BusApp](https://github.com/Emanoel-H/Java-Mastery), a console application, rebuilt with JWT authentication, role-based and ownership-based authorization, BCrypt password hashing, Bean Validation, centralized error handling, automated tests (unit tests and Testcontainers), Docker Compose and continuous integration on GitHub Actions.

---

## 📋 Table of Contents

- [About](#about)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Endpoints](#endpoints)
- [Authentication and Authorization](#authentication-and-authorization)
- [Business Rules](#business-rules)
- [Validation](#validation)
- [Error Handling](#error-handling)
- [Getting Started](#getting-started)
- [Testing](#testing)
- [Continuous Integration](#continuous-integration)
- [Known Limitations](#known-limitations)
  
---

## About

busapp-api manages bus trips and tickets through a REST interface. Two user types interact with the system:

- **Bus Companies**: register, publish and manage their own trips, update their profile
- **Travelers**: browse trips, buy tickets for themselves, cancel with a credit refund

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1 |
| ORM | Spring Data JPA / Hibernate |
| Database | PostgreSQL 18 |
| Security | Spring Security, JWT (jjwt), BCrypt, CORS |
| Distance API | OSRM (real route) with Haversine fallback |
| Validation | Jakarta Bean Validation (`@Valid`, custom `@ValidCpf`) |
| Testing | JUnit (Jupiter), Mockito, AssertJ, Testcontainers |
| API testing | Postman collection (authorization matrix) |
| Containers | Docker, Docker Compose |
| CI | GitHub Actions |
| Build | Maven (wrapper) |
| Utilities | Lombok, Jackson |

---

## Project Structure

```
.
├── .github/workflows/ci.yml           # build and tests on every push and pull request
├── docker/initdb/                     # states and cities seed (IBGE data)
├── postman/                           # collection and local environment (authorization matrix)
├── Dockerfile                         # multi-stage build (JDK to build, JRE to run)
├── docker-compose.yml                 # db (PostgreSQL 18) + api
├── .env.example                       # variables expected by docker-compose
└── src/
    ├── main/java/br/com/javamastery/busapp_api/
    │   ├── client/                    # OsrmClient (@Component): OSRM distance + Haversine fallback
    │   │   └── dto/                   # OsrmResponse, OsrmRoute
    │   ├── controller/                # Address, Auth, BusCompany, BusTicket, Traveler, Trip
    │   ├── dto/                       # request/response DTOs per resource
    │   ├── exception/                 # GlobalExceptionHandler, HandlerConfig
    │   ├── model/                     # JPA entities (BusCompany, BusTicket, City, State, Traveler, Trip)
    │   ├── repository/                # Spring Data repositories, JOIN FETCH queries
    │   ├── security/                  # JwtFilter, JwtService, SecurityConfig (roles, CORS, BCrypt)
    │   ├── service/                   # business rules and ownership checks
    │   └── validation/                # @ValidCpf + CpfValidator
    └── test/java/br/com/javamastery/busapp_api/
        ├── repository/                # BusTicketRepositoryTest (Testcontainers)
        ├── security/                  # JwtServiceTest
        ├── service/                   # one test class per service
        └── validation/                # CpfValidatorTest
```

---

## Endpoints

"Owner" means the authenticated user can only touch their own data (see [Authorization](#authentication-and-authorization)).

### Auth: `/auth`

| Method | Path | Access | Status |
|---|---|---|---|
| `POST` | `/auth/login` | Public | `200 OK` |

```json
// Request
{ "email": "user@email.com", "password": "senha123" }

// Response
{ "token": "eyJ...", "email": "user@email.com", "role": "TRAVELER" }
```

### Address: `/address` (public)

| Method | Path | Description |
|---|---|---|
| `GET` | `/address/states` | List all states |
| `GET` | `/address/states/{uf}/cities` | List cities by UF |
| `GET` | `/address/cities?city=name` | Search by name prefix |

### Bus Company: `/companies`

| Method | Path | Access | Status |
|---|---|---|---|
| `POST` | `/companies` | Public | `201 Created` |
| `GET` | `/companies/{id}` | COMPANY (owner) | `200 OK` |
| `PUT` | `/companies/{id}` | COMPANY (owner) | `200 OK` |
| `DELETE` | `/companies/{id}` | COMPANY (owner) | `204 No Content` |

### Traveler: `/travelers`

| Method | Path | Access | Status |
|---|---|---|---|
| `POST` | `/travelers` | Public | `201 Created` |
| `GET` | `/travelers/{id}` | TRAVELER (owner) | `200 OK` |
| `PUT` | `/travelers/{id}` | TRAVELER (owner) | `200 OK` |
| `DELETE` | `/travelers/{id}` | TRAVELER (owner) | `204 No Content` |

### Trip: `/trips`

| Method | Path | Access | Status |
|---|---|---|---|
| `POST` | `/trips` | COMPANY (owner) | `201 Created` |
| `GET` | `/trips` | Public | `200 OK` |
| `GET` | `/trips?originCode=X&destinationCode=Y` | Public | `200 OK` |
| `GET` | `/trips?companyId=X` | Public | `200 OK` |
| `GET` | `/trips/{code}` | Public | `200 OK` |
| `GET` | `/trips/suggested-price?originCode=X&destinationCode=Y` | Public | `200 OK` |
| `PUT` | `/trips/{code}` | COMPANY (owner) | `200 OK` |
| `DELETE` | `/trips/{code}` | COMPANY (owner) | `204 No Content` |

### Ticket: `/tickets`

| Method | Path | Access | Status |
|---|---|---|---|
| `POST` | `/tickets` | TRAVELER (owner) | `201 Created` |
| `GET` | `/tickets/{code}` | TRAVELER (owner) | `200 OK` |
| `GET` | `/tickets?traveler_id=X` | TRAVELER (owner) | `200 OK` |
| `GET` | `/tickets?traveler_id=X&includeCanceled=true` | TRAVELER (owner) | `200 OK` |
| `PATCH` | `/tickets/{code}/cancel` | TRAVELER (owner) | `200 OK` |

---

## Authentication and Authorization

### Authentication (JWT)

Protected endpoints require:

```
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

Tokens encode the user's `email` and `role` (`TRAVELER` or `COMPANY`). The signing secret and the token lifetime come from the environment (see [Getting Started](#getting-started)); no secret is stored in the repository.

### Authorization, in two layers

1. **Role** (`SecurityConfig`). Rules are evaluated top to bottom and the first match wins. Anything not listed is denied (`anyRequest().denyAll()`), so a new endpoint is blocked until it is explicitly opened.
   - Public: registration, login, address lookups and `GET /trips/**`
   - `COMPANY`: create, update and delete trips, and everything under `/companies/**`
   - `TRAVELER`: everything under `/travelers/**` and `/tickets/**`
2. **Ownership** (services). Every service method receives the authenticated user's email (taken from the token) and compares it with the owner of the resource (`assertOwner`). A company cannot change another company's trips, and a traveler cannot read, buy for or cancel another traveler's tickets. The ownership check runs **before** any business rule, so a stranger never learns the state of a resource they do not own.

### 401 versus 403

| Situation | Status | Produced by |
|---|---|---|
| No token, invalid or expired token | `401` | security filter chain |
| Wrong email or password at login | `401` | `AuthService` |
| Valid token but wrong role (for example, a traveler creating a trip) | `403` | security filter chain |
| Valid token and right role, but not the owner | `403` | service layer |

Responses produced by the security filter chain carry only the status code. Responses produced by the services carry the JSON body described in [Error Handling](#error-handling).

### CORS

For browser clients, the allowed origins are the local development servers (`http://localhost:4200`, `http://localhost:5173`, `http://localhost:5500`), with the methods `GET, POST, PUT, PATCH, DELETE, OPTIONS` and the headers `Authorization` and `Content-Type`. Preflight (`OPTIONS`) requests are answered by Spring Security's CORS filter before authorization. For a real deployment, the allowed origins should come from configuration.

---

## Business Rules

- Passwords are hashed with **BCrypt** on registration and verified with `passwordEncoder.matches()` on login
- A traveler can only buy tickets for themselves, and a company can only manage its own trips
- Tickets can only be canceled up to **1 hour before departure**
- Cancellation refunds the full ticket price as **credits** to the traveler. Credits come only from cancellations (there is no top-up endpoint)
- Trips with associated tickets **cannot be deactivated** (soft delete)
- Ticket price is **locked at purchase time** via `@PrePersist`
- Only **active trips** can be booked
- Distance is calculated through the **OSRM API** with a **Haversine fallback**
- Suggested price = distance (km) × R$ 0.35
- CPF and CNPJ are stored as digits only. Uniqueness is checked on creation and also on update (ignoring the record itself)

---

## Validation

| Field | Rule |
|---|---|
| `cpf` | `@ValidCpf`: accepts masked or plain input; checks length, rejects repeated digits, validates both check digits. Stored as 11 digits |
| `cnpj` | `@Pattern(regexp = "\\d{14}")` |
| `telephone` | `@Pattern(regexp = "\\d{10,11}")` |
| `email` | `@Email` |
| `password` | `@Size(min = 6, max = 16)` |
| `birthDate` | `@NotNull` + `@Past` |
| `departureDate` | `@NotNull` + `@Future` |
| `price` | `@DecimalMin("0.01")` |

All request bodies are validated with `@Valid`.

---

## Error Handling

Errors raised by the application share one JSON shape:

```json
{
  "TimeStamp": "2026-11-28T10:00:00",
  "Status": 403,
  "Message": "You can only access your own tickets"
}
```

| Scenario | HTTP Status |
|---|---|
| Resource not found | `404 Not Found` |
| Duplicate email / CNPJ / CPF (create or update) | `409 Conflict` |
| Trip has associated tickets | `409 Conflict` |
| Cancellation window expired | `400 Bad Request` |
| Ticket already canceled | `400 Bad Request` |
| Trip no longer active | `400 Bad Request` |
| Validation failure | `400 Bad Request` |
| Missing or invalid token, or invalid credentials | `401 Unauthorized` |
| Wrong role, or resource owned by someone else | `403 Forbidden` |

---

## Getting Started

### Option A: Docker Compose (recommended)

**Prerequisites:** Docker Desktop (Compose v2).

1. Copy `.env.example` to `.env` and fill in the values (`.env` is git-ignored):

   | Variable | Meaning |
   |---|---|
   | `DB_NAME`, `DB_USER`, `DB_PASSWORD` | PostgreSQL database and credentials |
   | `JWT_SECRET` | HMAC secret, **at least 32 characters** |
   | `JWT_EXPIRATION` | token lifetime in milliseconds (for example `86400000`) |

2. Build and start everything:

   ```bash
   docker compose up --build
   ```

3. Check it:

   ```bash
   curl http://localhost:8080/address/states   # 27 states
   ```

The stack has two services:

| Service | What it does |
|---|---|
| `db` | PostgreSQL 18 with a named volume (`pgdata`) and a `pg_isready` healthcheck. On the first run it executes the scripts in `docker/initdb/`, which create and seed the `states` and `cities` tables (IBGE data). The port is **not** published to the host. |
| `api` | Built from the multi-stage `Dockerfile` (Maven + JDK to build with `-DskipTests`, then a slim JRE image). Starts only when `db` is healthy. Receives the datasource URL (host `db`), credentials and JWT settings from environment variables, and runs with `TZ=America/Sao_Paulo`. |

Useful commands:

```bash
docker compose logs -f api   # follow the API logs
docker compose down          # stop and remove containers, KEEPS the database volume
docker compose down -v       # also deletes the volume: empty database, seed runs again
```

The seed scripts only run when the data volume is empty.

### Option B: Run locally (without Docker)

**Prerequisites:** Java 21, PostgreSQL 14+ and the seed from `docker/initdb/` applied to your database (the `states` and `cities` tables must be populated).

Set these environment variables (Spring Boot maps them to the matching properties, so nothing sensitive goes into files):

| Variable | Example |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/busapp` |
| `SPRING_DATASOURCE_USERNAME` | your database user |
| `SPRING_DATASOURCE_PASSWORD` | your database password |
| `JWT_SECRET` | at least 32 characters |
| `JWT_EXPIRATION` | `86400000` |

Then run:

```bash
./mvnw spring-boot:run
```

The API is available at `http://localhost:8080`.

---

## Testing

```bash
./mvnw test
```

Docker must be running: the repository test and the context test start a real PostgreSQL 18 container through Testcontainers, so no database or environment variables are needed.

| Test class | Tests | What it covers |
|---|---|---|
| `AuthServiceTest` | 4 | company login, traveler login, unknown email, wrong password (no token issued) |
| `BusCompanyServiceTest` | 11 | email and CNPJ conflicts (register and update), register, update, delete, not found, `FORBIDDEN` for non-owners |
| `BusTicketServiceTest` | 12 | buy, cancel rules (already canceled, 1-hour window, refund and accumulation), lookups, `FORBIDDEN` on buy, cancel and list, empty list |
| `TravelerServiceTest` | 15 | email and CPF conflicts (including masked CPF and update), register, find, delete, `addCredits` rules, CPF stored without mask, `FORBIDDEN` for non-owners |
| `TripServiceTest` | 14 | create with OSRM distance, update, soft delete blocked by tickets, list filters, `suggestPrice`, `FORBIDDEN` for other companies |
| `JwtServiceTest` | 6 | token round trip, expired token, wrong secret, garbage input |
| `CpfValidatorTest` | 9 | valid and masked CPFs, wrong check digit, repeated digits, wrong length, non-numeric, `null` |
| `BusTicketRepositoryTest` | 5 | JPQL `JOIN FETCH` queries against a real PostgreSQL 18 (Testcontainers): lookup by code, active versus all tickets, `existsByTripId` |
| `BusappApiApplicationTests` | 1 | the Spring context loads against a Testcontainers PostgreSQL |

**Total: 77 tests.**

### Conventions

- `given / when / then` structure and descriptive `@DisplayName`.
- Failure tests assert both the `HttpStatus` and the message, so a test cannot pass for the wrong reason (an unstubbed `Optional` returns empty and would also give a 404).
- `verify(..., never()).save(...)` and `verifyNoInteractions(...)` on every rejected path, to prove nothing was persisted and that authorization runs before business rules.
- `City` and `State` have no setters, so fixtures are built with `ReflectionTestUtils.setField`.
- `ArgumentCaptor` checks what the service actually put inside the saved entity (for example, the distance coming from OSRM).
- Pure-logic classes (`CpfValidator`, `JwtService`) are tested without Mockito; `@ParameterizedTest` covers many inputs in a few lines.
- Tests are self-contained: they do not depend on a local database or on environment variables.

### Authorization matrix (Postman)

The `postman/` folder holds a collection and a `local` environment that exercise the security rules end to end against the running stack (two companies and two travelers, one request per scenario). Start from a clean database, then run the collection with the Collection Runner:

```bash
docker compose down -v && docker compose up -d --build
```

Representative checks:

| Scenario | Expected |
|---|---|
| Create a trip without a token | `401` |
| A traveler creates a trip | `403` (role) |
| Company B creates a trip for company A | `403` (owner) |
| Company B updates or deletes company A's trip | `403` (owner) |
| Traveler B buys, reads, lists or cancels traveler A's tickets | `403` (owner) |
| A company reads a ticket | `403` (role) |
| Traveler A cancels their own ticket | `200`, credits refunded |
| Cancel the same ticket again | `400` |
| Any route that is not listed | denied |

---

## Continuous Integration

`.github/workflows/ci.yml` runs on every push to `main` and on every pull request. It checks out the code, sets up Temurin JDK 21 with the Maven cache, and runs `./mvnw -B verify`, which compiles the project and runs all tests, including the Testcontainers ones (GitHub's Ubuntu runners ship with Docker).

---

## Known Limitations

- **Traveler `age` in create/update responses.** `age` is computed by the database (`@Formula`) when a row is read. `POST /travelers` and `PUT /travelers/{id}` return the entity that was just saved, so their response shows a stale `age` (`0` right after creation). `GET` returns the correct value. The formula also uses PostgreSQL-specific SQL.
- **Deleting an account that has related data.** Deleting a traveler who has tickets, or a company who has trips, fails on a foreign key and returns `500` instead of `409`.
- **`busCompanyId` in `POST /trips` is redundant.** It is validated against the token's owner, but the company could be derived from the token and the field removed.
- **Email is unique per table, not across them.** The same email can exist as a company and as a traveler. Login tries the company first.
- **The cancellation window uses the server clock.** `departureDate` and `departureTime` are entered in local (Brasília) time, so the server timezone must match. The compose file sets `TZ=America/Sao_Paulo`; running the jar elsewhere requires the same.
- **JWT has no refresh or revocation.** Tokens live until they expire.
- **JPQL is exercised by tests only for `BusTicketRepository`.** The other repository queries are covered indirectly by the Postman matrix.

---

## Author

Developed by [Emanoel H](https://github.com/Emanoel-H) as part of a Java learning journey focused on Spring Boot, REST API design, Spring Security, testing and professional software architecture.
