# Monetra

> See your money differently.

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)

A personal finance manager with deterministic `BigDecimal` / integer-paise (`₹` INR) accounting, in-browser bank statement CSV import, savings goal feasibility, a deterministic What-If simulator, and optional Groq AI-assisted budgeting.

## Features

- **Workspace UI:** Clean `#FFFFFF` / `#F7F7F5` workspace with left sidebar navigation (`Overview`, `Transactions`, `Import CSV`, `Savings Goals`, `Budgets`, `What-If Simulator`, `AI Insights`), Recharts visualizations, and `₹` (INR) formatting.
- **Transactions & Categories CRUD:** Paginated, filterable transaction management (type, category, date range, amount range) and category management (`409 Conflict` if in use).
- **In-Browser Bank Statement CSV Import:**
  - Parses CSVs locally in the browser (BOM, CRLF/LF, quoted fields, `YYYY-MM-DD` and `DD/MM/YYYY` dates, signed or `credit`/`debit` columns).
  - Auto-detects `date`, `description`, `credit`, `debit`, `reference`, and `category` headers.
  - Detects suspected duplicates via reference or normalized fingerprint with manual override support.
- **Automatic Categorization:** Matches CSV `category` columns, learned merchant-to-category rules (`localStorage`), and keyword rules; marks unknown/ambiguous rows as `Uncategorized`, displays the match reason, and supports bulk assignment.
- **Savings Goals & Feasibility Engine:** Tracks target amount, explicit allocated savings, deadline, and monthly contribution; flags infeasible goals against disposable income and suggests extended deadlines or adjusted targets.
- **Financial What-If Simulator:** Integer-paise (`₹`) deterministic projections over 3–36 months with income deltas, category expense cuts (preserving essential categories by default), new recurring costs, one-time expenses, and Baseline vs. Scenario Recharts line charts.
- **Deterministic & Guarded AI Budgeting:** `GroqClient` sits behind `AiClient`, sends only PII-free aggregated numbers when consented, validates every rule in `BudgetValidator`, retries once on failure, and falls back to `DeterministicBudgetPlanner` (`source = FALLBACK`).
- **Explainable Spending Anomalies:** Uses robust Median/MAD thresholds in Java with minimum sample size (`>= 3`), minimum absolute amount (`₹500.00`), zero-dispersion handling, expected range, and local dismissal (explicitly labeled as unusual spending, not fraud detection).
- **Stateless JWT & Per-User Isolation:** Spring Security + HS256 JWT + BCrypt password hashing with `user_id` ownership enforced across all PostgreSQL tables.

## Architecture

```mermaid
flowchart LR
    UI["Next.js Frontend<br/>(TypeScript, Tailwind, Recharts,<br/>CSV Import, What-If Simulator, Goals)"] -->|Bearer JWT| API["Spring Boot REST API<br/>(Controllers + Security Filter)"]
    API --> SVC["Services<br/>(Category, Transaction, Analytics,<br/>Median/MAD Anomaly, BudgetValidator, Fallback)"]
    SVC --> DB[("PostgreSQL 16<br/>(Flyway Migrations)")]
    SVC -->|PII-free aggregates<br/>with consent| AI["GroqClient (RestClient)<br/>Groq API"]
    AI -.->|timeout / 429 / 5xx /<br/>invalid JSON or rules| SVC
```

## Screenshots

### Overview
![Overview](docs/screenshots/overview.png)

### Transactions
![Transactions](docs/screenshots/transactions.png)

### Import Bank Statement (CSV)
![Import Bank Statement](docs/screenshots/import-bank-statement.png)

### Savings Goals & Feasibility
![Savings Goals](docs/screenshots/saving-goals.png)

### Budget Generator
![Budgets](docs/screenshots/budgets.png)

### Financial What-If Simulator
![What-If Simulator](docs/screenshots/what-if-simulator.png)

### AI Insights & Unusual Spending
![AI Insights](docs/screenshots/AI-insighs.png)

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

### Demo Flow

1. Sign in as `demo@finsight.dev` and review **Overview** (summary cards + expense breakdown chart).
2. Open **Import CSV** and upload a bank statement (`date,description,credit,debit,balance,category`), review auto-categorized rows, and import.
3. Open **Savings Goals** to check feasibility against monthly disposable income.
4. Open **What-If Simulator** to model income changes, category cuts, or one-time expenses over 3–36 months.
5. Open **Budgets** or **AI Insights** with consent checked to generate a validated AI budget or inspect Median/MAD unusual spending observations.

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

## Running Tests & Measured Results

### Backend (`JUnit 5`, `Mockito`, `@WebMvcTest`, `MockRestServiceServer`, `Testcontainers PostgreSQL`)

```bash
mvn -B -f backend/pom.xml verify
```

Last verified run: **`73` tests run, `0` failures, `0` errors, `0` skipped**.

### Frontend (`Vitest` + `Next.js`)

```bash
cd frontend
npm test
npm run build
```

Last verified run: **`11` Vitest tests passed (`3` suites: `goals`, `simulator`, `csvImport`)** and **`next build` exited `0`**.
