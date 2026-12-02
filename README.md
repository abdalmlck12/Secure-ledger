# Secure Ledger

A full-stack transaction ledger: users sign in, record payments and review their own history through a REST API and a responsive web app.

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA / Hibernate, Flyway, springdoc (OpenAPI 3.0) |
| Database | PostgreSQL 17 |
| Frontend | Vue 3, TypeScript, Vite, Tailwind CSS 4, Pinia, TanStack Query, Zod, vee-validate, Axios |
| Delivery | Docker Compose (PostgreSQL + backend + nginx serving the frontend) |

## Quick start

Requirements: Docker with Compose v2. Nothing else is needed to run the stack.

```bash
docker compose up --build
```

The first build takes a few minutes. When the database and backend report healthy and the frontend is running (`docker compose ps`):

| What | URL |
|---|---|
| Web app | <http://localhost:3000> |
| API (Swagger UI) | <http://localhost:8080/swagger-ui.html> |
| OpenAPI 3.0 spec | <http://localhost:8080/v3/api-docs> |
| Health check | <http://localhost:8080/actuator/health> |

### Demo accounts

Created by the Flyway seed migration. Demo credentials only.

| User | Password |
|---|---|
| `abd@example.com` | `Abd#2026pass` |
| `bob@example.com` | `Bob#2026pass` |

A few demo transactions are seeded for the first user. Sign in as the second user to see that nothing of the first user's data is visible.

### Stop and reset

```bash
docker compose down        # stop, keep the database
docker compose down -v     # stop and delete the database (re-seeds on the next start)
```

## Architecture

```text
Browser ──► nginx (frontend container, :3000)
              │   /        static Vue application
              └── /api/*   reverse proxy ──► Spring Boot (backend, :8080) ──► PostgreSQL (:5432)
```

The browser only talks to its own origin. nginx forwards /api to the backend, so no cross-origin request happens in the Docker setup. CORS is still configured on the backend (explicit origins from CORS_ORIGINS) for the Vite dev server on port 5173.

Backend layering: controller (HTTP only) → service (rules and transactions) → repository (queries). Entities never leave the service: responses are DTOs.

## API

All endpoints except login need Authorization: Bearer <token>. Try them in Swagger UI (Authorize button) or import `TransactionLedgerBE/PostmanCollection.json` (requests include test scripts and ownership checks).

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/login` | Email and password in, JWT out (valid 30 minutes) |
| GET | `/api/transactions` | The caller's transactions, paginated |
| POST | `/api/transactions` | Record a transaction |

List parameters (all optional, any combination): page, size (max 100), sort (createdAt or amount, e.g. amount,asc), from and to (dates, the end date is inclusive, UTC days), currency, minAmount, maxAmount.

Create takes amount, currency, description, counterpartyIban and an Idempotency-Key header (a UUID):

| Result | Meaning |
|---|---|
| `201` | Created; the response body contains the transaction |
| `200` + `Idempotent-Replayed: true` | Same key and same body as an earlier request: the original is returned, nothing new is created |
| `409` | Same key, different body |
| `422` | Validation failed, with a list of field errors |
| `400` | Missing or malformed Idempotency-Key, or malformed JSON |

Errors always have one shape:

```json
{ "timestamp": "2026-11-29T17:57:36Z", "status": 422, "error": "Unprocessable Entity",
  "message": "One or more fields are invalid",
  "errors": [ { "field": "amount", "message": "must be greater than 0" } ] }
```

## Security decisions

- **Authorization:** Users only see their own data (broken object level authorization). The user id comes from the verified token and never from the request. Every history query is built with the owner condition (`TransactionSpecs.forUser`). Tests cover ownership at the repository, web and full API level.
- **Authentication:** BCrypt password hashes and stateless HS256 JWT. Unknown email and wrong password give the same message, and the unknown-email path still runs a BCrypt comparison so response time does not reveal which emails exist. The application refuses to start without `JWT_SECRET` or with a secret shorter than 32 bytes.
- **CSRF:** Protection is disabled on purpose: the token travels in a header, not a cookie, so there is no ambient credential to forge a request with.
- **Input and output:** Sort fields are whitelisted (sorting by a password hash is refused), page size is capped, unknown JSON properties are ignored (a `userId` in a body changes nothing), and 5xx responses never contain internal details; they are logged server side.
- **Database:** Check constraints reject a non-positive amount, a malformed currency and a malformed IBAN even if application validation had a bug.
- **Transport and browser:** nginx sends a Content-Security-Policy, X-Frame-Options: DENY, `nosniff` and a no-referrer policy. The CSP allows inline styles (UI libraries set them) but only same-origin scripts.

## Data integrity and performance

- Money is `NUMERIC(19,4)` / `BigDecimal` (never floating point); timestamps are `TIMESTAMPTZ` / `Instant`; ids are UUIDs.
- **Idempotent create:** A unique constraint on `(user_id, idempotency_key)` plus a service that replays the stored result makes retries and double clicks safe. The create method is deliberately not wrapped in one transaction: when two identical requests race, the loser's insert fails on the constraint, and inside a single transaction that failure would poison the transaction and prevent reading the winner's row.
- **Validation:** Positive amount, at most 2 decimals, 1,000,000,000 maximum, ISO 4217 currency, IBAN with the ISO 13616 mod-97 checksum (spaces and lower case accepted, stored normalized), description up to 140 characters.
- The ledger has no update or delete endpoint, and the entity is immutable in Hibernate.
- Indexes for date-range and amount-sorted history: `(user_id, created_at DESC)` and `(user_id, amount)`. A repository test runs `EXPLAIN` and asserts that both indexes are usable for those queries.

## Frontend notes

- **Query cache:** Each combination of page, size, sort and filters is its own TanStack Query cache entry, fresh for 5 minutes. Page 1 → page 2 → page 1 is answered from the cache. The list state lives in the URL, so the browser Back button and page refreshes behave. Creating a transaction invalidates the cache; the Refresh button forces a reload.
- **Session:** The token is in memory only (not in localStorage, sessionStorage or a cookie). A page refresh signs the user out; the login page says so. Token expiry signs the user out and brings them back to the page they were on after signing in again.
- **Access rules:** Signed-out users are sent to the login page (and returned afterwards, same-site paths only, to avoid an open redirect), signed-in users are kept off the login page, a 403 shows a notice and returns to the home page, and a 401 ends the session.
- **Validation:** Zod schemas (login, create transaction, filters, URL parameters and API responses) are run by vee-validate. Errors appear after a field is left and then update on every keystroke; backend field errors (422) appear under the same inputs.
- Cached data is cleared on sign-in and sign-out and cache keys contain the user id, so one user's data is never shown to the next.
- Responsive layout: a sortable table from tablet width up, cards on phones.

## Configuration

Docker Compose reads a `.env` file next to `docker-compose.yml` (copy `.env.example`). Every value has a demo default so `docker compose up` works unchanged.

| Variable | Purpose | Demo default |
|---|---|---|
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | PostgreSQL | `ledger` |
| `JWT_SECRET` | HS256 signing key, at least 32 characters | Demo value in the Compose file |
| `CORS_ORIGINS` | Comma-separated browser origins the API accepts | `http://localhost:5173,http://localhost:3000` |

The defaults are for demonstration only. Set your own JWT_SECRET and DB_PASSWORD for anything real. The backend itself has no default for the secret.

## Development without Docker for the apps

Requirements: JDK 21, Node 22.18+ (or 24.12+), Docker for the database.

```bash
docker compose up db -d                       # PostgreSQL only

cd TransactionLedgerBE
# PowerShell: $env:JWT_SECRET = "at-least-32-characters-long-random-text"
./mvnw spring-boot:run                        # http://localhost:8080

cd ../TransactionLedgerFE
npm install
npm run dev                                   # http://localhost:5173 (proxies /api to :8080)
```

## Tests

```bash
cd TransactionLedgerBE
./mvnw test

cd ../TransactionLedgerFE
npm run test:unit -- --run
npm run type-check
```

Backend: unit tests (IBAN and currency validators, request validation, JWT handling, the transaction service), controller tests with the real security chain and a mocked service, repository tests and full API tests against a real PostgreSQL with the real Flyway migrations. Frontend: unit tests for the validation schemas, the IBAN check, URL-state parsing and redirect safety.

## Project layout

```text
.
├── docker-compose.yml
├── .env.example
├── TransactionLedgerBE/PostmanCollection.json
├── TransactionLedgerBE/         Spring Boot application
│   ├── Dockerfile
│   └── src/main/java/.../{config,controller,service,repository,model,dto,security,validation,exceptionHandling}
│   └── src/main/resources/db/migration/   Flyway: schema, seed users, demo data
└── TransactionLedgerFE/         Vue application
    ├── Dockerfile, nginx.conf
    └── src/{api,components,composables,router,schemas,stores,utils,views}
```

## Trade-offs and what I would add next

- Amounts travel as JSON numbers. That is exact for 2 decimals up to 1 billion; a production payment API would use strings or integer minor units.
- Validation rules exist in Java and in Zod. The backend is authoritative and its errors are shown in the form, but the two can drift; the browser's currency list and Java's are not identical.
- No login rate limiting or lockout, no refresh tokens, no roles. Each is a natural next step.
- Pagination is offset-based, which is fine at this scale; keyset pagination would suit very large histories.
- Swagger UI is public here for review. In production it would be disabled or protected.