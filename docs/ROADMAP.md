# Development Roadmap — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Project** | SpendWise — Smart Expense Management & Analytics System |
| **Owner** | Yash Ravindra Dalvi |
| **Current Phase** | **Phase 8 — Complete (Pending Review)** |
| **Last Updated** | 2026-12-30 |

---

## Progress Tracker

| Phase | Title | Status | Target Focus |
| :-: | :--- | :--- | :--- |
| 1 | Requirements and Architecture | **Approved (with corrections)** | PRD, Architecture, DB, API, Test Strategy, Roadmap, README; `UDD-01`–`UDD-06` approved |
| 2 | Project Initialization | **Approved (Committed & Pushed)** | `scripts/setup-java.ps1`, Git `main` + `.gitignore`, Spring Boot `4.1.4` + `mvnw`, fail-closed `/api/dev/status`, React/Vite + Recharts, dev proxy & `.env.example` |
| 3 | Database Implementation | **Approved (Committed & Pushed — `8c2bede`)** | MariaDB `11.4.14` (`127.0.0.1:3307`), Flyway `V1`/`V2`, 5 JPA entities & repositories, `spendwise` & `spendwise_test` verified (16/16 backend tests) |
| 4 | Authentication and Security | **Approved (Committed & Pushed — `adc44eb`)** | Spring Security `7.1.4` sessions, SPA CSRF, BCrypt, prod fail-closed guards, bounded rate limiter, 8 `/auth/*` & `/profile/*` APIs (**52/52** backend tests) |
| 5 | Transaction and Category APIs | **Approved (Committed & Pushed — `39169e0`)** | 6 `/categories` & 5 `/transactions` APIs, `MoneyUtils`/`StrictMoneyDeserializer`, JPA `Specification` + `@EntityGraph`, frontend services (**81/81** backend tests) |
| 6 | Budget, Dashboard, Analytics & Reports APIs | **Approved (Committed & Pushed — `4bf0e82`)** | All remaining 18 endpoints (37/37 total): `/health`, `/budgets*`, `/dashboard/summary`, `/analytics/*`, `/reports/*` + safe CSV export, isolated `/auth/demo` & `/demo/reset`, 5 frontend services (**103/103** backend tests + live E2E) |
| 7 | Frontend Development | **Complete (Verified)** | Full React 19 + Recharts UI, Light/Dark/System themes, WCAG 2.2 AA components, lazy-loaded routes, all 37 `/api/v1/` endpoints wired (**20/20** baseline Vitest tests) |
| 7.1 | Premium UI/UX Redesign & Interactive Experience | **Approved (Committed & Pushed — `7bb51b5`)** | Fintech design system, custom monogram & favicon, alternating landing page, interactive Product & Analytics showcases, bento features, 4-step journey, animated FAQ accordion, Midnight Navy sidebar, split Auth layout, hero Available Balance card, `prefers-reduced-motion` scroll reveals |
| 8 | Frontend–Backend Integration & Hardening | **Complete (Pending Review)** | All **37/37** `/api/v1/` endpoints verified live, `DEF-01`–`DEF-07` fixed (exact budget rounding, demo concurrency lock, expired-demo restart, loading-skeleton guards, CSV Blob error decode, multi-tab logout sync), **`106/106`** backend, **`31/31`** frontend, DB integrity + prod readiness docs |
| 9 | Software Testing and Automation | Not Started | JaCoCo coverage, BVA, security audit, Postman/Newman, Selenium + TestNG POM suite |
| 10 | Docker and CI/CD | Not Started | Dockerfiles, `docker-compose.yml` (MariaDB 11.4 LTS), GitHub Actions pipeline |
| 11 | Production Deployment | Not Started | HTTPS reverse proxy, prod env secrets, demo seeding/cleanup, smoke checks |
| 12 | Documentation and Portfolio Integration | Not Started | Screenshots, demo walkthrough, OpenAPI/Swagger polish, resume/GitHub portfolio write-up |

---

## Phase Details & Completion Criteria

### Phase 1: Requirements and Architecture
- **Deliverables:** `docs/PRD.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE_DESIGN.md`, `docs/API_CONTRACT.md`, `docs/TEST_STRATEGY.md`, `docs/ROADMAP.md`, `README.md`.
- **Completion Criteria:** Environment verified without altering global configs; all 7 docs created, internally consistent, reviewed; zero application code written; approval requested.

### Phase 2: Project Initialization
- **Deliverables:** Process-scoped `scripts/setup-java.ps1` (preserving global Java 8 / Hadoop), Git repo on `main` + comprehensive `.gitignore`, `backend/` Spring Boot `4.1.4` with Maven Wrapper (`mvnw`/`mvnw.cmd`), modular package structure, dev-only `/api/dev/status` smoke endpoint, `frontend/` React + Vite + React Router + Axios + Recharts + Lucide React foundation with `/api` proxy, `backend/.env.example`, `frontend/.env.example`.
- **Completion Criteria:** Java 21 script works; Maven Wrapper builds, tests, and packages without a DB; Spring Boot starts cleanly; React frontend builds, lints, and previews cleanly; Git clean of build artifacts and secrets; no global Windows configs modified.

### Phase 3: Database Implementation
- **Deliverables:** Target **MariaDB `11.4 LTS`** (`11.4.14-MariaDB` on `127.0.0.1:3307`) with separate `spendwise` and `spendwise_test` databases and three least-privilege accounts (`spendwise_app`, `spendwise_migrator`, `spendwise_test_user`); Flyway `V1__create_core_schema.sql` & `V2__seed_default_category_templates.sql`; JPA entity mappings (`BaseAuditableEntity`, `User`, `DefaultCategoryTemplate`, `Category`, `Transaction`, `Budget`); repositories; Hibernate `ddl-auto=validate` verified on both databases.
- **Completion Criteria:** Migrations run cleanly from scratch on MariaDB 11.4 LTS; composite FK, `CHECK`, `UNIQUE`, and `ON DELETE RESTRICT` rules verified via DB tests (including safe user/demo deletion order). *(Verified 2026-12-29: 16/16 backend tests passed including 11/11 MariaDB integration tests; 5 tables, 13 templates, 35 domain constraints, and cross-DB/DDL isolation confirmed.)*

### Phase 4: Authentication and Security
- **Deliverables:** `SecurityConfig`, session cookie + `CookieCsrfTokenRepository`, CORS env allowlist, rate limiting filter, `GlobalExceptionHandler`, `/auth/*`, `/profile/*`, and Demo Mode auth foundation, unit & security tests.
- **Completion Criteria:** Register clones default categories; login/logout/session persistence works; CSRF and `401`/`403`/`429` verified; zero password hashes leaked.

### Phase 5: Transaction and Category APIs
- **Deliverables:** Complete `/api/v1/categories` (6 endpoints) and `/api/v1/transactions` (5 endpoints), JPA Specifications for dynamic filtering/search/pagination, allowlisted sort fields, ownership + type validation tests.
- **Completion Criteria:** All negative cases (IDOR, type mismatch, archived category, SQLi payloads, invalid pagination) pass automated tests.

### Phase 6: Budget, Dashboard, Analytics & Reports APIs
- **Deliverables:** `/api/v1/budgets` (6 endpoints incl. `copy`), `/api/v1/dashboard/summary`, `/api/v1/analytics/*` (5 endpoints), `/api/v1/reports/*` (3 endpoints incl. formula-safe CSV export), `/api/v1/demo/reset`.
- **Completion Criteria:** All 37 planned API endpoints implemented; `BigDecimal` math verified; empty-period zero-filling and zero-denominator `null` deltas verified.

### Phase 7: Frontend Development
- **Deliverables:** Responsive SaaS layout (sidebar + topbar), CSS variable design tokens for Light/Dark/System themes, accessible contrast, reusable loading/empty/error components, INR formatter, all 9 pages built cleanly with mockable API layer (no hardcoded fake stats in real user views).
- **Completion Criteria:** Production Vite build passes; responsive across desktop/tablet/mobile; keyboard accessible forms.

### Phase 7.1: Premium UI/UX Redesign & Interactive Experience
- **Deliverables:** Updated [docs/FRONTEND_DESIGN.md](FRONTEND_DESIGN.md) v2.0.0, Midnight Navy/Royal Blue/Emerald/Teal/Soft Ivory/Amber design system, custom SVG logo & favicon, sticky landing navigation with active section highlighting, interactive Product Walkthrough & Recharts Analytics showcases, bento feature mini-previews, 4-step journey, truthful Security & Engineering panel, 2-column animated FAQ accordion, verified portfolio (`https://dalviyash25.github.io/`) & GitHub footer links, Midnight Navy sidebar rail, split Auth shell, hero Available Balance card with quick actions, and `prefers-reduced-motion`-safe scroll reveals.
- **Completion Criteria:** All backend (`103/103`) and frontend (`27/27`) tests green, ESLint `0` errors, Vite production build green, live browser checks passing across `1440×900`, `1280×800`, `768×1024`, `390×844`, and `360×800`, pending Phase 7 acceptance items closed, zero secrets exposed.

### Phase 8: Frontend–Backend Integration
- **Deliverables:** Wired API client (`credentials: 'include'`, `X-XSRF-TOKEN` bootstrap), Vite dev proxy, `ProtectedRoute`, end-to-end flows for auth, dashboard, transactions, categories, budgets, analytics charts, CSV export, profile, and Demo Mode.
- **Completion Criteria:** All core user stories (`US-01`–`US-11`) work seamlessly against live MariaDB with zero console errors.

### Phase 9: Software Testing and Automation
- **Deliverables:** Full JUnit 5/Mockito suite with JaCoCo report, BVA parameterized tests, full security test matrix (`SEC-01`–`SEC-15`), Postman collection + Newman CLI run, Selenium WebDriver + TestNG POM suite.
- **Completion Criteria:** Coverage targets measured and met; regression suite green; test report documented honestly.

### Phase 10: Docker and CI/CD
- **Deliverables:** Multi-stage `backend/Dockerfile`, `frontend/Dockerfile` (Nginx), `docker-compose.yml` upgrading MariaDB to `10.11+` / `11.4+` LTS, GitHub Actions workflow (build, backend tests, frontend lint/build, Newman checks).
- **Completion Criteria:** One-command containerized startup verified; CI pipeline green on repository commits.

### Phase 11: Production Deployment
- **Deliverables:** Hosted backend, frontend, and managed MariaDB with HTTPS/TLS, production secrets configured in platform environment variables, `SESSION_COOKIE_SECURE=true`, demo cleanup scheduler active, uptime health check.
- **Completion Criteria:** Live URL verified across auth, CRUD, charts, CSV export, and Demo Mode without exposing real credentials.

### Phase 12: Documentation and Portfolio Integration
- **Deliverables:** Updated `README.md` with honest final status, architecture/ERD diagrams, real UI screenshots (light + dark), OpenAPI/Swagger UI link, Postman badge, test report summary, and deployment instructions.
- **Completion Criteria:** Portfolio-ready repository reviewed for zero secrets, zero dead links, and clear engineering narrative.
