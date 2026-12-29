# System Architecture — SpendWise

| Attribute | Details |
| :--- | :--- |
| **System** | SpendWise — Smart Expense Management & Analytics System |
| **Architecture Style** | Modular Monolith (Layered N-Tier) |
| **Document Version** | 1.2.0 |
| **Status** | Phase 4 — Authentication, Authorization & Security Implemented (Pending Review) |
| **Last Updated** | 2026-12-29 |

---

## 1. Architecture Overview & Decisions

SpendWise uses a **modular monolithic architecture** combining a **Spring Boot 4.1.4 (Java 21)** REST API backend, a **React + Vite** single-page application (SPA) frontend, and a **MariaDB 11.4 LTS** relational database (introduced in Phase 3).

### Why a Modular Monolith?
Given the portfolio goal and target development hardware (**Intel Core i3-5005U, 12 GB RAM**), a modular monolith provides:
- **Simple Local Footprint:** One JVM process + one Vite dev server + local XAMPP MariaDB (~1–1.5 GB total RAM).
- **Strong Transactional Guarantees:** ACID transactions across category validation, transaction writes, and budget calculations without distributed sagas.
- **Zero Operational Bloat:** Avoids microservices, Kubernetes, message brokers (Kafka/RabbitMQ), and service meshes that add complexity without product benefit at this scale.
- **Clean Modularity:** Package boundaries allow straightforward future extraction if scale ever demands it.

### Architecture Decision Records (ADRs)

| ADR | Decision | Rationale | Trade-offs |
| :--- | :--- | :--- | :--- |
| **ADR-001** | **Modular Monolith** over Microservices | Optimal for single-developer portfolio, ACID integrity, and low-RAM dev hardware. | Shares single deployment unit and JVM memory pool. |
| **ADR-002** | **Spring Security Session Cookies (`HttpOnly`, `SameSite=Lax`) + CSRF Token** over JWT in `localStorage` | Immediate server-side logout/revocation, immune to XSS token exfiltration from `localStorage`, built-in Spring Security integration. | Requires CSRF token handling (`X-XSRF-TOKEN`) in SPA; horizontal scaling requires shared session store (Spring Session JDBC/Redis). |
| **ADR-003** | **`BigDecimal` + `DECIMAL(15,2)`** for all money | Eliminates IEEE-754 floating-point precision loss (e.g., `0.1 + 0.2 != 0.3`). | Slightly more verbose arithmetic and explicit rounding (`HALF_UP`); serialized as numeric strings or exact decimals in JSON (standardized below). |
| **ADR-004** | **User-Owned Cloned Default Categories** (no `NULL user_id` shared rows) | Avoids MariaDB `NULL` uniqueness quirks, avoids InnoDB FK+generated column limits, enables per-user customization/archiving, and enforces uniform `user_id` ownership checks. | Small storage duplication (~12–15 tiny rows per user); mitigated by `default_category_templates` table. |
| **ADR-005** | **Composite Foreign Keys `(category_id, user_id, type)`** | Guarantees same-user ownership AND income/expense type consistency directly inside MariaDB InnoDB as defense-in-depth beyond service validation. | Category `type` becomes immutable once created (aligned with financial auditability). |
| **ADR-006** | **Flyway SQL Migrations** (`ddl-auto: validate`) | Repeatable, version-controlled schema evolution; prevents accidental Hibernate auto-DDL drift. | Spring Boot `4.1.4` uses `spring-boot-starter-flyway` + `flyway-mysql` (`12.4.0`), with `clean-disabled=true`. |
| **ADR-007** | **JSON API Monetary Values as Two-Decimal Strings** | Approved (`UDD-02`): serialize monetary amounts as exact two-decimal JSON strings (e.g., `"1250.50"`) backed by Java `BigDecimal` and DB `DECIMAL(15,2)`. | Avoids IEEE-754 drift across JSON/JS; frontend parses safely for Recharts display and formats via `Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })`. |
| **ADR-008** | **Versioned REST API under `/api/v1/`** | Explicit contract stability for frontend, Postman/Newman, and future mobile/clients. | Path versioning adds minor boilerplate on future breaking changes. |

---

## 2. System Architecture Diagram

```mermaid
flowchart LR
    subgraph Client["Presentation Layer (Browser)"]
        UI["React + Vite SPA\n(JavaScript, CSS, Recharts)"]
    end

    subgraph Proxy["Dev Proxy / Prod Reverse Proxy"]
        RP["Vite Dev Proxy (/api -> :8080)\nor Nginx / HTTPS Gateway"]
    end

    subgraph Backend["Spring Boot 21 Modular Monolith (:8080)"]
        SEC["Security Filter Chain\n(Session Auth, CSRF, CORS,\nSecurity Headers, Rate Limit)"]
        CTRL["REST Controllers\n(/api/v1/*, Bean Validation)"]
        EXC["GlobalExceptionHandler\n(@RestControllerAdvice)"]
        SVC["Service Layer\n(@Transactional Business Logic,\nOwnership Checks, BigDecimal Math)"]
        REPO["Spring Data JPA Repositories\n(Parameterized Queries)"]
        DOM["Entities, DTOs & Mappers\n(Strict Entity-DTO Boundary)"]
    end

    subgraph DB["Persistence Layer"]
        MARIADB[("MariaDB 11.4 LTS (Target from Phase 3)\nSeparate spendwise / spendwise_test DBs\nInnoDB, utf8mb4, Flyway")]
    end

    UI <-->|"HTTPS / JSON + Cookies\n(SPENDWISE_SESSION, XSRF-TOKEN)"| RP
    RP <--> SEC
    SEC --> CTRL
    CTRL <--> SVC
    CTRL -.->|"Validation / Domain Exceptions"| EXC
    SVC <--> REPO
    SVC <--> DOM
    REPO <-->|"JDBC (MariaDB Connector/J)"| MARIADB
```

---

## 3. Component Responsibilities & Package Structure

### 3.1 Backend Package Layout (`backend/src/main/java/com/spendwise/`)

```text
com.spendwise
├── SpendWiseApplication.java
├── config/                 # SecurityConfig, CorsConfig, ClockConfig, WebMvcConfig
├── security/               # CustomUserDetails, UserDetailsServiceImpl, AuthEntryPoint,
│                           # AccessDeniedHandler, CsrfCookieFilter, RateLimitFilter
├── common/                 # ApiError, ApiResponse, PageResponse, MoneyUtils,
│   ├── exception/          # ResourceNotFoundException, ConflictException, BadRequestException,
│   │                       # ForbiddenException, GlobalExceptionHandler
│   └── audit/              # BaseAuditableEntity (created_at, updated_at in UTC)
├── auth/                   # AuthController, AuthService, DTOs (Register/Login/AuthUser)
├── user/                   # User, UserRepository, ProfileController, ProfileService, DTOs
├── category/               # Category, DefaultCategoryTemplate, CategoryRepository,
│                           # CategoryController, CategoryService, DTOs
├── transaction/            # Transaction, PaymentMethod, TransactionType, TransactionRepository,
│                           # TransactionSpecification, TransactionController, TransactionService, DTOs
├── budget/                 # Budget, BudgetStatus, BudgetRepository,
│                           # BudgetController, BudgetService, DTOs
├── dashboard/              # DashboardController, DashboardService, DTOs
├── analytics/              # AnalyticsController, AnalyticsService, AnalyticsRepository (queries), DTOs
├── report/                 # ReportController, ReportService, CsvExportService, DTOs
└── demo/                   # DemoController, DemoDataService (synthetic INR seed/reset)
```

*(Note: Packaging **by feature/module** inside a layered structure keeps each module cohesive while preserving explicit `Controller -> Service -> Repository -> Entity` separation.)*

### 3.2 Frontend Directory Layout (`frontend/src/`)

```text
frontend/src/
├── api/                    # Axios/Fetch client (credentials: 'include', X-XSRF-TOKEN header)
├── components/             # Reusable UI: Sidebar, Topbar, KpiCard, DataTable, Modal,
│   ├── charts/             # IncomeExpenseChart, CategoryDonutChart, TrendLineChart
│   └── common/             # LoadingSkeleton, EmptyState, ErrorBanner, ConfirmDialog, CurrencyText
├── context/                # AuthContext, ThemeContext (LIGHT/DARK/SYSTEM)
├── hooks/                  # useDebounce, usePagination, useFilters, useMediaQuery
├── pages/                  # LoginPage, RegisterPage, DashboardPage, TransactionsPage,
│                           # CategoriesPage, BudgetsPage, AnalyticsPage, ReportsPage, ProfilePage
├── utils/                  # formatINR.js, dateUtils.js, validation.js
├── styles/                 # CSS variables (design tokens, dark/light themes), global.css
├── App.jsx                 # Route definitions & ProtectedRoute wrapper
└── main.jsx
```

---

## 4. Request Lifecycle

```mermaid
sequenceDiagram
    actor User
    participant SPA as React SPA
    participant SEC as Spring Security Chain
    participant CTRL as REST Controller
    participant SVC as Service Layer
    participant DB as MariaDB (InnoDB)

    User->>SPA: Submit "Add Expense" (₹450.00)
    SPA->>SEC: POST /api/v1/transactions\n(Cookie: SPENDWISE_SESSION, Header: X-XSRF-TOKEN)
    SEC->>SEC: 1. Validate session & resolve UserDetails
    SEC->>SEC: 2. Validate CSRF token & CORS headers
    SEC->>CTRL: Forward authenticated request
    CTRL->>CTRL: 3. Bean Validation (@Valid DTO)
    CTRL->>SVC: createTransaction(currentUserId, requestDto)
    SVC->>DB: 4. BEGIN TRANSACTION
    SVC->>DB: 5. Fetch category WHERE id=? AND user_id=?
    SVC->>SVC: 6. Verify not archived & type == category.type
    SVC->>DB: 7. INSERT INTO transactions (...)
    SVC->>DB: 8. COMMIT
    SVC-->>CTRL: TransactionResponse DTO
    CTRL-->>SPA: 201 Created + Location header + JSON body
    SPA->>User: Show toast & refresh ledger / dashboard state
```

### Error Handling Flow
If validation fails at step 3, CSRF fails at step 2, or business rules fail at step 6:
1. Spring raises a typed exception (`MethodArgumentNotValidException`, `ResourceNotFoundException`, `ConflictException`, `BusinessRuleException`, `AccessDeniedException`).
2. `GlobalExceptionHandler` maps it to the standardized `ApiError` JSON format (no stack traces, no SQL messages, no internal class names).
3. A correlation `traceId` (MDC) is included in the response and server logs for safe debugging.

---

## 5. Security Architecture

| Layer | Control | Implementation Strategy |
| :--- | :--- | :--- |
| **Authentication** | Password Hashing | `BCryptPasswordEncoder` (strength configurable via `SECURITY_BCRYPT_STRENGTH`, default `10`–`12`, verified on i3-5005U). |
| **Session** | Stateful Cookie Session | `SPENDWISE_SESSION` (`HttpOnly`, `SameSite=Lax`, `Secure` via `SESSION_COOKIE_SECURE=true` in prod). Timeout: `30m` idle (configurable). Session fixation protection (`changeSessionId()`). |
| **CSRF** | SPA Double-Submit Token | Spring Security `7.1.4` `.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))` (`CookieCsrfTokenRepository.withHttpOnlyFalse()`, `SameSite=Lax`, `Secure` in prod) + single-cookie rotation on register/login/logout/password change. |
| **CORS** | Disabled by Default / Strict Allowlist | Same-origin via Vite dev proxy (`/api -> :8080`). Optional `CORS_ALLOWED_ORIGINS` rejects wildcard `*` when credentials are enabled. |
| **Authorization** | Ownership Enforcement (IDOR Defense) | Controllers extract `userId` strictly from `SecurityContextHolder`—never from request body/query params. Repositories use `findByIdAndUserId(...)`. Composite FKs enforce ownership at DB level too. |
| **Input Validation** | Strict Allowlisting | Jakarta Bean Validation (`@NotBlank`, `@Positive`, `@Digits(integer=13, fraction=2)`, `@Size`, `@Pattern`, `@Email`). Sort columns checked against static `Set<String>`. |
| **SQL Injection** | Parameterized Queries | Spring Data JPA derived queries, JPQL/Criteria API with bound parameters. Zero string-concatenated SQL. LIKE wildcards escaped. |
| **XSS & Headers** | Browser Hardening | React auto-escaping (no `dangerouslySetInnerHTML`), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Content-Security-Policy` tailored for SPA. |
| **CSV Injection** | Export Sanitization | Any CSV cell beginning with `=`, `+`, `-`, `@`, `\t`, or `\r` is prefixed with `'` before RFC-4180 quoting. |
| **Secrets** | Env-Based Config | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`, `APP_DEMO_ENABLED`, `APP_DEMO_PASSWORD`. `.env` is gitignored; only `.env.example` committed. |
| **Abuse Protection** | Lightweight Rate Limiting | Single-instance `InMemoryRateLimiter` (fixed-window + lockout) on `/api/v1/auth/login` (`5` fails / `60s` per IP+email) and `/api/v1/auth/register` (`10` / `60s` per IP). See `docs/AUTHENTICATION_SECURITY.md` for distributed replacement plan. |
| **Error Privacy** | Safe Responses | Generic login failure (`INVALID_CREDENTIALS`), `404` on foreign resource IDs (prevents resource enumeration), no stack traces in HTTP bodies. |

### Session vs. JWT Trade-Off Summary
- **Chosen for MVP:** Server-side HTTP Session cookie (`HttpOnly`, `SameSite=Lax`) + CSRF token.
- **Why not JWT in `localStorage`?** Browser-accessible tokens are vulnerable to XSS exfiltration and cannot be revoked instantly without maintaining a server-side blocklist (which recreates session state anyway).
- **When to reconsider:** If SpendWise later adds a native mobile app or scales to multiple stateless replicas, introduce Spring Session JDBC/Redis (keeps cookie auth) or OAuth2/OIDC short-lived access tokens + rotating `HttpOnly` refresh cookies.

### Demo Mode Isolation Strategy (Approved — `UDD-04`)
- Marked with `users.is_demo = 1` and controlled via `APP_DEMO_ENABLED` env flag.
- **Approved approach:** Provision **temporary, isolated synthetic demo accounts per visitor** (random alias `demo-<uuid>@demo.spendwise.local`, random unexposed password, seeded synthetic INR transactions spanning 6 months, automatic expiry and scheduled cleanup of inactive demo accounts).
- Ensures concurrent visitors/recruiters never overwrite each other's changes. Implementation is deferred to later phases (Phases 4–6 / 8).

---

## 6. Technology Selection Rationale

| Technology | Role | Rationale |
| :--- | :--- | :--- |
| **Java 21 LTS** | Backend Language | Current LTS installed (`21.0.12.1`), records for DTOs, switch expressions, strong type safety. |
| **Spring Boot `4.1.4`** | Backend Framework | Approved (`UDD-01`): latest verified stable 4.1.x patch release on Maven Central & Spring Initializr, compatible with Java 21 (uses modular `spring-boot-starter-webmvc` & `spring-boot-starter-validation` starters). |
| **Spring Web & Validation** | REST API Layer | Declarative routing, Jackson JSON, Jakarta Bean Validation. |
| **Spring Data JPA / Hibernate** | ORM & Data Access | Clean repository abstractions, Criteria/Specification filtering, automatic MariaDB dialect detection. |
| **MariaDB Connector/J** | JDBC Driver | Official native driver (`org.mariadb.jdbc.Driver`) avoids MySQL connector dialect mismatches. |
| **Flyway** | Schema Migrations | Versioned SQL scripts via `spring-boot-starter-flyway` + `flyway-mysql` (`12.4.0`). |
| **Maven Wrapper (`mvnw`)** | Build Tool | Reproducible builds without requiring global Maven install. |
| **React + Vite (JavaScript)** | Frontend SPA | Fast HMR on i3-5005U, minimal bundle overhead, clean component architecture. |
| **Plain CSS (CSS Variables)** | Styling | Zero runtime overhead, clean dark/light theme tokens, demonstrates strong CSS fundamentals. |
| **Recharts** | Data Visualization | Approved (`UDD-03`): declarative React JSX charts, responsive containers, clean tooltips. |
| **JUnit 5 + Mockito** | Unit & Integration Tests | Standard Java testing stack with Spring Boot Test support. |
| **Postman / Newman** | API Contract Testing | Repeatable CLI execution in CI/CD (Phase 10). |
| **Selenium WebDriver + TestNG** | UI Automation | Matches requested portfolio QA stack; both Chrome and Edge are installed locally. |
| **Docker & GitHub Actions (Later)** | Containerization & CI/CD | Deferred to Phase 10 because Docker is not currently installed locally. |

---

## 7. Hardware & Environment Constraints

| Component | Detected Value | Architectural Implication |
| :--- | :--- | :--- |
| **OS** | Windows 11 Pro (`10.0.22621`) | Use `mvnw.cmd` locally and keep scripts cross-platform (Linux containers later). |
| **CPU** | Intel Core i3-5005U (2C/4T, 2.0 GHz) | Avoid heavy local Docker clusters; tune JVM (`-Xmx512m`) and BCrypt strength (`10`–`11` dev, `12` prod). |
| **RAM** | 11.9 GB total | Comfortable for Spring Boot + Vite + MariaDB + IDE + Chrome Selenium tests. |
| **JDK** | `jdk-21.0.12.1` installed; global `JAVA_HOME` points to `jdk1.8.0_202` (Java 8 / Hadoop preserved) | Resolved per-project (`UDD-06`) via `scripts/setup-java.ps1` (process-scoped only; never edits Windows global env vars). |
| **Node.js / npm** | `v24.11.1` / `11.6.2` | Compatible with latest Vite & React tooling. |
| **MariaDB** | XAMPP `10.4.32` is **EOL** (not supported production target) | **Target MariaDB `11.4 LTS`** from Phase 3 onward (with separate `spendwise` and `spendwise_test` DBs). Do not modify XAMPP in Phase 2. |
| **Maven / Docker** | Not installed globally | Maven Wrapper solves Maven; Docker deferred to Phase 10. |

---

## 8. Approved Architecture Decisions (`UDD-01` – `UDD-06`)

| ID | Decision Topic | Approved Decision | Status |
| :--- | :--- | :--- | :--- |
| `UDD-01` | **Spring Boot Generation** | Latest supported stable **Spring Boot `4.1.x`** patch release (`4.1.4`), compatible with Java 21. No snapshots/milestones/RCs. | **Approved & Implemented (Phase 2)** |
| `UDD-02` | **Monetary JSON Type** | **Two-decimal JSON strings** (e.g., `"1250.50"`) in API responses/requests; `BigDecimal` in Java; `DECIMAL(15,2)` in DB. | **Approved** |
| `UDD-03` | **Chart Library** | **Recharts** for frontend analytics visualizations. | **Approved & Installed (Phase 2)** |
| `UDD-04` | **Demo Mode Model** | Temporary, **isolated demo accounts per visitor** with expiry and cleanup (implemented in later phase). | **Approved** |
| `UDD-05` | **Integration Test Database** | Separate MariaDB **`spendwise_test`** database with dedicated credentials; never modifies dev or prod data. | **Approved (Phase 3+)** |
| `UDD-06` | **`JAVA_HOME` Resolution** | Project-specific **`scripts/setup-java.ps1`** script; global Windows Java 8 / Hadoop env vars preserved untouched. | **Approved & Implemented (Phase 2)** |
| `DB-01` | **Supported MariaDB Target** | **MariaDB `11.4 LTS`** from Phase 3 onward. Local XAMPP `10.4.32` is EOL and must **not** be treated as a supported production target. | **Approved (Phase 3+)** |
