# FinSight

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)

A personal finance manager with deterministic `BigDecimal` accounting and guarded AI-assisted budgeting.

## Key Engineering Principles

- **Money is never calculated by the LLM:** All totals, averages, savings rates, anomaly thresholds, and budget validations run in Java using `BigDecimal` (`NUMERIC(12,2)`, scale `2`, `RoundingMode.HALF_EVEN`).
- **Guarded AI pipeline:** `GroqClient` sits behind an `AiClient` interface, sends only PII-free aggregated numbers, deserializes with strict Jackson settings, validates every rule in `BudgetValidator`, retries once on failure, and degrades to a deterministic fallback (`source = FALLBACK`) without returning a `500`.
- **Stateless JWT & per-user isolation:** Spring Security + HS256 JWT + BCrypt password hashing with `user_id` ownership enforced across categories, transactions, savings goals, analytics, and budgets.

## Architecture

```mermaid
flowchart LR
    UI["Next.js Frontend<br/>(TypeScript, Tailwind, Recharts)"] -->|Bearer JWT| API["Spring Boot REST API<br/>(Controllers + Security Filter)"]
    API --> SVC["Services<br/>(Category, Transaction, Analytics,<br/>Anomaly, BudgetValidator, Fallback)"]
    SVC --> DB[("PostgreSQL 16<br/>(Flyway Migrations)")]
    SVC -->|PII-free aggregates<br/>with consent| AI["GroqClient (RestClient)<br/>Groq API"]
    AI -.->|timeout / 429 / 5xx /<br/>invalid JSON or rules| SVC
```

## Quick Start

### 1. Configure environment (optional)

```bash
cp .env.example .env
```

The backend runs with safe defaults and works offline using the deterministic budget fallback even if `GROQ_API_KEY` is left unset.

### 2. Start PostgreSQL and Backend

```bash
docker compose up --build -d
```

- Health check: `http://localhost:8080/actuator/health`
- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Flyway automatically applies `V1__init.sql`, `V2__auth_and_ownership.sql`, and `V3__seed_demo.sql` on startup.

### 3. Start the Frontend

```bash
cd frontend
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000) and either register a new account or sign in with the seeded demo account:

- **Email:** `demo@finsight.dev`
- **Password:** `DemoPass123!`

## REST API Overview

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register a user and return a JWT |
| POST | `/api/auth/login` | Authenticate and return a JWT |
| GET / POST / DELETE | `/api/categories` | List, create, and delete user categories (`409` if in use) |
| GET / POST / PUT / DELETE | `/api/transactions` | Paginated, filterable transaction CRUD |
| GET / POST | `/api/savings-goals` | List and create savings goals |
| GET | `/api/analytics/summary` | Income, expenditure, savings rate, category breakdown |
| GET | `/api/analytics/trends` | Monthly income, expenditure, and net savings |
| POST | `/api/budgets/generate` | Generate, validate, and save a budget (`AI` or `FALLBACK`) |
| GET | `/api/budgets` | List saved budgets |
| POST | `/api/ai/insights` | Generate insights & anomaly explanations (requires `consent: true`) |

## Running Tests

### Backend (`JUnit 5`, `Mockito`, `@WebMvcTest`, `MockRestServiceServer`, `Testcontainers PostgreSQL`)

```bash
mvn -B -f backend/pom.xml verify
```

### Frontend

```bash
cd frontend
npm run build
```
