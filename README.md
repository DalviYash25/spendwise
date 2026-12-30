# SpendWise — Smart Expense Management & Analytics System

![Status](https://img.shields.io/badge/Status-Phase%208%20(Integration%20Hardened)-emerald)
![Java](https://img.shields.io/badge/Java-21%20LTS-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.4-brightgreen)
![React](https://img.shields.io/badge/Frontend-React%2019%20%2B%20Vite%208-61DAFB)
![MariaDB](https://img.shields.io/badge/Database-MariaDB%2011.4.14%20LTS-003545)
![Currency](https://img.shields.io/badge/Default%20Currency-INR%20(%E2%82%B9)-emerald)

> **Project Owner:** Yash Ravindra Dalvi · [Portfolio](https://dalviyash25.github.io/) · [GitHub](https://github.com/DalviYash25)
> **Current Phase:** **Phase 8 Complete (Pending Review) — Full-Stack Integration Hardening & 37/37 Live API Verification** (`106/106` backend tests, `31/31` Vitest frontend tests, ESLint `0` errors, Vite 8 build green, `0` prod npm vulnerabilities, live browser E2E checks verified.)

---

## 1. Introduction

**SpendWise** is an industry-oriented, full-stack personal expense management and analytics system built as a portfolio engineering project. It enables individuals to securely track income and expenses in INR (`₹`), organize records with custom categories, monitor monthly budgets with overspending indicators, visualize spending trends, and export clean CSV reports—without connecting to external bank accounts or exposing personal financial data.

---

## 2. Environment Prerequisites

| Tool | Required / Verified Version | Notes |
| :--- | :--- | :--- |
| **OS** | Windows 11 (cross-platform scripts planned later) | Tested on Intel Core i3-5005U / 12 GB RAM |
| **Java JDK** | **JDK 21 LTS** (`21.0.12.1`) | Global Java 8 / Hadoop env vars are preserved untouched |
| **Node.js / npm** | Node `24.11.1` / npm `11.6.2` | For React + Vite frontend |
| **Git** | `2.53.0` | Repository initialized on `main` |
| **Maven** | Not required globally | Uses bundled Maven Wrapper (`mvnw.cmd` / Maven `3.10.2`) |
| **MariaDB (Phase 3+)** | **MariaDB `11.4 LTS`** | Not required in Phase 2. *(Local XAMPP `10.4.32` is EOL and not a supported production target.)* |

---

## 3. Java 21 Process Setup (Windows PowerShell)

To keep any existing Java 8 / Hadoop environment variables intact, **dot-source** `scripts/setup-java.ps1` in each PowerShell terminal before running Maven commands:

```powershell
# Default JDK path (C:\Program Files\Java\jdk-21.0.12.1)
. .\scripts\setup-java.ps1

# Override JDK path for another machine
. .\scripts\setup-java.ps1 -JavaHome "D:\JDKs\jdk-21"

# Or override via environment variable
$env:SPENDWISE_JAVA_HOME = "D:\JDKs\jdk-21"
. .\scripts\setup-java.ps1
```

> **Important:** The leading dot and space (`. `) runs the script in your **current session** so `JAVA_HOME` and `PATH` persist in that terminal without changing global Windows User or Machine environment variables.

---

## 4. Running Locally (Phase 2 Foundation)

### Backend (Spring Boot `4.1.4` on port `8080`, no database required)
```powershell
. .\scripts\setup-java.ps1
cd backend

# Run automated tests and build executable JAR
.\mvnw.cmd -B clean verify

# Start development server (default fail-closed: /api/dev/status is DISABLED)
.\mvnw.cmd spring-boot:run

# Optional: start with explicit dev profile AND opt-in smoke endpoint
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:SPENDWISE_DEV_STATUS_ENABLED = "true"
.\mvnw.cmd spring-boot:run
```
- Dev-only smoke endpoint: `http://localhost:8080/api/dev/status` *(requires **both** `dev` profile and `SPENDWISE_DEV_STATUS_ENABLED=true`; returns `404` by default and is intentionally separate from `/api/v1/*`)*
- Environment template: [backend/.env.example](backend/.env.example)

### Frontend (React `19` + Vite `8` on port `5173`)
```powershell
cd frontend

# Install dependencies
npm install

# Start local dev server (proxies /api -> http://localhost:8080)
npm run dev

# Run frontend tests, lint & production build
npm test
npm run lint
npm run build

# Preview production build
npm run preview
```
- Local preview URL: `http://localhost:5173/`
- Environment template: [frontend/.env.example](frontend/.env.example)

---

## 5. Approved Technology Stack & Decisions

- **Backend (`UDD-01`):** Java 21 LTS, **Spring Boot `4.1.4`** (latest stable 4.1.x), `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, Maven Wrapper (`3.10.2`). *(Spring Security, JPA, MariaDB Connector/J, and Flyway will be added in Phases 3–4.)*
- **Monetary Representation (`UDD-02`):** Two-decimal JSON strings (e.g., `"1250.50"`), Java `BigDecimal`, DB `DECIMAL(15,2)`.
- **Frontend (`UDD-03`):** React `19`, Vite `8`, JavaScript, Plain CSS, React Router, Axios, **Recharts**, Lucide React.
- **Demo Mode (`UDD-04`):** Temporary, isolated synthetic demo accounts per visitor with expiry and cleanup (planned for later phases).
- **Database (`UDD-05`):** Target **MariaDB `11.4 LTS`** from Phase 3 onward with separate `spendwise` and `spendwise_test` databases.
- **Java Setup (`UDD-06`):** Project-specific `scripts/setup-java.ps1` (no global Windows env modifications).
- **DevOps (Planned):** Docker & GitHub Actions CI/CD in Phase 10.

---

## 6. Project Folder Structure

```text
spendwise/
├── backend/
│   ├── .mvn/wrapper/
│   ├── src/
│   │   ├── main/java/com/spendwise/
│   │   │   ├── SpendwiseBackendApplication.java
│   │   │   ├── config/        # DevStatusController (Phase 2 dev-only smoke check)
│   │   │   ├── common/        # Planned shared DTOs, exceptions, MoneyUtils
│   │   │   ├── auth/          # Planned Phase 4
│   │   │   ├── user/          # Planned Phase 3–4
│   │   │   ├── category/      # Planned Phase 3 & 5
│   │   │   ├── transaction/   # Planned Phase 3 & 5
│   │   │   ├── budget/        # Planned Phase 3 & 6
│   │   │   ├── analytics/     # Planned Phase 6
│   │   │   └── report/        # Planned Phase 6
│   │   ├── main/resources/application.properties
│   │   └── test/java/com/spendwise/
│   ├── .env.example
│   ├── mvnw / mvnw.cmd
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── components/        # LoadingState, ErrorState
│   │   ├── layouts/           # AppLayout
│   │   ├── pages/             # WelcomePage, NotFoundPage
│   │   ├── services/          # apiClient.js (relative /api proxy)
│   │   ├── styles/            # global.css (light/dark CSS variables)
│   │   ├── App.jsx
│   │   └── main.jsx
│   ├── .env.example
│   ├── eslint.config.js
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.js
├── docs/                      # Architecture, PRD, DB, API, Test & Roadmap docs
├── scripts/
│   └── setup-java.ps1
├── .gitignore
└── README.md
```

---

## 7. Documentation Index

| Document | Contents |
| :--- | :--- |
| [docs/PRD.md](docs/PRD.md) | Product overview, personas, **42 functional requirements**, NFRs, user stories, acceptance criteria |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | ADRs, Mermaid diagrams, security architecture, approved `UDD-01`–`UDD-06` decisions |
| [docs/DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md) | Mermaid ERD, **5 normalized tables**, composite FKs, MariaDB 11.4 LTS target, indexing |
| [docs/API_CONTRACT.md](docs/API_CONTRACT.md) | **37/37 `/api/v1/` endpoints implemented**, two-decimal string money format, validation, pagination |
| [docs/AUTHENTICATION_SECURITY.md](docs/AUTHENTICATION_SECURITY.md) | Phase 4 security architecture: sessions, SPA CSRF, BCrypt, rate limiting, prod fail-closed guards |
| [docs/TRANSACTION_CATEGORY_API.md](docs/TRANSACTION_CATEGORY_API.md) | Phase 5 category & transaction APIs, business rules, decimal handling, filtering/pagination |
| [docs/BUDGET_ANALYTICS_REPORTS.md](docs/BUDGET_ANALYTICS_REPORTS.md) | Phase 6 budget, dashboard, analytics, reports, CSV formula safety, `EXPLAIN` observations |
| [docs/DEMO_MODE.md](docs/DEMO_MODE.md) | Isolated per-visitor demo mode architecture, TTL expiry, rate limits, cleanup scheduler |
| [docs/FRONTEND_DESIGN.md](docs/FRONTEND_DESIGN.md) | Phase 7.1 design system, themes, component architecture, routes, accessibility, and Vitest strategy |
| [docs/INTEGRATION_VERIFICATION.md](docs/INTEGRATION_VERIFICATION.md) | Phase 8 defects fixed, financial reconciliation, DB integrity, security, and performance results |
| [docs/API_INTEGRATION_MATRIX.md](docs/API_INTEGRATION_MATRIX.md) | Complete live verification matrix across all 37 `/api/v1/` endpoints |
| [docs/PRODUCTION_READINESS.md](docs/PRODUCTION_READINESS.md) | Single-instance limits and Phase 10/11 Docker, CI/CD, and HTTPS prerequisites |
| [docs/DATABASE_SETUP.md](docs/DATABASE_SETUP.md) | Local MariaDB `11.4.14` setup, least-privilege users, env loader, Flyway & `spendwise_test` guide |
| [docs/TEST_STRATEGY.md](docs/TEST_STRATEGY.md) | Testing pyramid, BVA matrix, 15 security test cases, Phase 3 & 4 verified results, Selenium plan |
| [docs/ROADMAP.md](docs/ROADMAP.md) | 12-phase roadmap, deliverables, completion criteria, live progress tracker |

---

## 8. Development Status (Honest Snapshot)

- **Completed:**
  - **Phase 1:** Requirements, architecture, database design, API contract, test strategy, roadmap.
  - **Phase 2:** Process-scoped Java 21 setup script, Git repo on `main` + `.gitignore`, Spring Boot `4.1.4` backend skeleton + dev-only smoke endpoint, React `19` + Vite `8` frontend foundation + `/api` proxy.
  - **Phase 3:** MariaDB `11.4.14` (`spendwise` & `spendwise_test`), Flyway `V1`/`V2`, 5 JPA entities & repositories, 16/16 backend tests verified (commit `8c2bede`).
  - **Phase 4:** Spring Security `7.1.4` stateful `SPENDWISE_SESSION` cookie auth, SPA CSRF, BCrypt, fail-closed `prod` validator, `@Profile("dev & !prod")` dev guard, bounded rate limiter, profile/password APIs (**52/52** backend tests, commit `adc44eb`).
  - **Phase 5:** Full `/api/v1/categories` (6) & `/api/v1/transactions` (5) APIs, strict `BigDecimal`/decimal-string handling, JPA `Specification` + LIKE escaping, frontend services (**81/81** backend tests, commit `39169e0`).
  - **Phase 6 (Approved — `4bf0e82`):** All remaining 18 endpoints (`/api/v1/health`, `/budgets*` + `/copy`, `/dashboard/summary`, `/analytics/*`, `/reports/*` incl. formula-safe CSV export, `/auth/demo`, `/demo/reset`), 5 frontend service modules, **103/103** backend tests passing.
  - **Phase 7 (Approved baseline):** Complete React 19 + Vite 8 + Recharts frontend with Light/Dark/System themes (zero-flash), collapsible sidebar & accessible mobile drawer, landing page, auth pages, Dashboard, Transactions, Categories, Budgets, Analytics, Reports/CSV export, Settings, isolated Demo Mode banner/reset, all 37 `/api/v1/` endpoints wired.
  - **Phase 7.1 (Committed — `7bb51b5`):** Premium fintech UI/UX redesign (`#0B1628` Midnight Navy, `#2563EB` Royal Blue, `#059669` Emerald, `#14B8A6` Teal, `#F8FAFC` Soft Ivory, `#F59E0B` Amber), custom SVG monogram & favicon, `Plus Jakarta Sans` + `Inter` typography, alternating landing page with sticky nav, interactive Product Walkthrough, bento feature mini-previews, 4-step journey, interactive Recharts Analytics showcase, truthful Security & Engineering panel, 2-column animated FAQ accordion, Back-to-Top button, verified portfolio/GitHub footer links, Midnight Navy sidebar rail, split Auth layout, hero Available Balance card with inline quick actions, `prefers-reduced-motion` scroll reveals.
  - **Phase 8 (Complete — Pending Review):** Full-stack integration hardening across all **37/37 `/api/v1/` endpoints** (`DEF-01`–`DEF-07` resolved: exact `BigDecimal` budget rounding classification, single-JVM `ReentrantLock` demo capacity enforcement, expired-demo restart exemption on `POST /api/v1/auth/demo`, infinite-skeleton fixes in `TransactionsPage`/`ReportsPage`, CSV Blob `ApiError` decoding, zero-token `BroadcastChannel` multi-tab logout + synchronous `userRef`), **`106/106`** backend tests, **`31/31`** Vitest frontend tests, ESLint `0` errors, Vite 8 build green, `0` prod npm vulnerabilities, DB integrity verified (`35` constraints, `0` orphans), and Phase 10/11 production readiness documented.
- **Not Yet Implemented:** Postman/Newman & Selenium WebDriver + TestNG E2E suites (Phase 9), Docker/CI/CD (Phase 10), and production deployment (Phase 11).

---

## 9. License

Created for educational and portfolio demonstration purposes. License selection (e.g., MIT) will be finalized prior to public release.
