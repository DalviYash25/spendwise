# Software Testing Strategy — SpendWise

| Attribute | Details |
| :--- | :--- |
| **System** | SpendWise — Smart Expense Management & Analytics System |
| **Test Lead** | Yash Ravindra Dalvi |
| **Document Version** | 1.5.0 |
| **Last Updated** | 2026-12-29 |

---

## 1. Testing Philosophy & Pyramid

SpendWise adopts a risk-based test pyramid tailored for lightweight local execution on Intel Core i3-5005U / 12 GB RAM:
1. **Unit Tests (Base — ~60%):** Fast, isolated JUnit 5 + Mockito tests covering `BigDecimal` math, budget thresholds, validation, CSV sanitization, and service authorization logic.
2. **Integration, Database & Security Tests (Middle — ~25%):** Spring Boot `@DataJpaTest` / `@SpringBootTest` + MockMvc validating SQL constraints, composite FKs, CSRF/session cookies, and cross-user isolation.
3. **API Contract Tests (~10%):** Postman/Newman collections executed against a running local backend covering happy paths, negative cases, and schema checks.
4. **End-to-End UI Automation (Top — ~5%):** Focused Selenium WebDriver + TestNG smoke and regression flows against critical user journeys (login, add transaction, filter, budget indicator, theme toggle, demo mode, CSV export).

---

## 2. Testing Levels & Tools

| Level | Scope | Tools | Execution Phase |
| :--- | :--- | :--- | :--- |
| **Unit Testing** | Services, mappers, `MoneyUtils`, CSV sanitizer, validators | JUnit 5, Mockito, AssertJ | Phases 4–6, 9 |
| **Integration Testing** | Controller + Service + Security + Validation stack | Spring Boot Test, MockMvc, Spring Security Test | Phases 4–6, 9 |
| **Database Testing** | Flyway migrations, `DECIMAL(15,2)` rounding, `CHECK` constraints, composite FKs, `RESTRICT` deletes, indexes | Dedicated MariaDB 11.4 LTS `spendwise_test` DB with separate credentials (`UDD-05`) | Phase 3, 9 |
| **Security Testing** | IDOR/cross-user access, auth bypass, CSRF enforcement, SQLi, XSS, CSV formula injection, password hashing, rate limiting | MockMvc Security Tests, Postman negative suite, manual OWASP Top 10 checklist | Phases 4–6, 9 |
| **API Testing** | All 37 `/api/v1/*` endpoints, status codes, schemas, pagination, filters | Postman + Newman CLI | Phase 9, 10 |
| **Boundary Value Analysis** | Monetary edges, date boundaries, pagination limits, budget thresholds, string lengths | JUnit 5 `@ParameterizedTest` + Postman | Phase 9 |
| **UI Automation (E2E)** | Critical browser journeys across Chrome (and Edge spot-check) | Selenium WebDriver + TestNG + Page Object Model (POM) | Phase 9 |
| **Regression Testing** | Automated suite run before tagging releases & in GitHub Actions | Maven Surefire/Failsafe + Newman + TestNG XML suite | Phase 9, 10 |

---

## 3. Target Test Coverage Goals

| Layer / Metric | Target Goal |
| :--- | :--- |
| **Backend Service Layer (Line / Branch)** | `>= 80%` line / `>= 70%` branch (JaCoCo) |
| **Financial & Budget Math (`MoneyUtils`, `BudgetService`)** | `100%` branch coverage |
| **Security & Ownership Rules** | `100%` of endpoints tested for unauthenticated (`401`) and cross-user access (`404`/`403`) |
| **API Endpoint Coverage (Postman/Newman)** | `100%` of active MVP endpoints (happy + key negative path) |
| **UI Critical Path Flows (Selenium)** | 10–15 stable, deterministic E2E scenarios |

*(Note: Targets are realistic portfolio engineering goals; no fabricated coverage numbers will be claimed until JaCoCo actually measures them in Phase 9.)*

---

## 4. Functional Test Scenarios by Module

| Module | Representative Scenarios |
| :--- | :--- |
| **M1 Auth** | Valid signup clones default categories; duplicate email -> `409`; weak password -> `400`; login sets `HttpOnly` cookie; logout invalidates session; `/auth/me` fails with `401` after logout. |
| **M2 Dashboard** | New empty user sees `0.00` KPIs & empty arrays (no fake data); income/expense/balance match SQL aggregates; recent transactions ordered `date DESC, id DESC`; month switch updates monthly summary only. |
| **M3 Transactions** | Create income & expense; edit updates category & amount; delete updates balance & budget; keyword search matches `title` and `description` case-insensitively; pagination & allowlisted sorting; combined filters (date + category + payment method). |
| **M4 Categories** | Custom category creation; duplicate `(type, name)` -> `409`; type immutability on `PUT`; archive hides from active list; delete unused -> `204`; delete referenced -> `409`. |
| **M5 Budgets** | Create budget for `EXPENSE` category -> `201`; budget for `INCOME` category -> `400`; duplicate `(category, year, month)` -> `409`; adding/editing/deleting expense recalculates utilization; copy previous month budgets (`MVP+`). |
| **M6 Analytics** | Income vs. expense zero-fills empty months; category share adds accurately; daily/monthly trend honors range limits; `compare` returns `null` % delta when previous spend is `0.00`. |
| **M7 Reports** | CSV export matches active filters; UTF-8 headers & filename valid; filtered JSON summary matches CSV row total; monthly report includes budget variance. |
| **M8 Profile** | Update full name, theme, alert threshold; change password with valid current password succeeds; wrong current password rejected; `passwordHash` absent from all responses. |
| **M9 Demo Mode** | Demo launch seeds synthetic INR data; demo banner shown; demo reset restores baseline rows; non-demo user calling `/demo/reset` gets `403`. |

---

## 5. Boundary Value Analysis (BVA) Matrix

| Field / Rule | Below Min (Reject) | Exact Min (Accept) | Exact Max (Accept) | Above Max (Reject) |
| :--- | :--- | :--- | :--- | :--- |
| Transaction `amount` | `0.00`, `-0.01` | `0.01` | `9999999999999.99` | `10000000000000.00`, `10.123` |
| Transaction `title` length | `""`, whitespace | 1 char | 120 chars | 121 chars |
| Transaction `description` length | — | `null` / `""` | 500 chars | 501 chars |
| Category `name` length | `"A"` (1 char) | 2 chars | 60 chars | 61 chars |
| Password length | 7 chars | 8 chars (complex) | 72 chars | 73 chars |
| `budgetAlertThresholdPct` | `0` | `1` | `100` | `101` |
| `budgetMonth` | `0` | `1` | `12` | `13` |
| Budget utilization (`threshold=80%`) | — | `79.99%` (`ON_TRACK`), `80.00%` (`WARNING`) | `100.00%` (`WARNING`) | `100.01%` (`EXCEEDED`) |
| Pagination `size` | `0`, `-1` | `1` | `100` | `101` (rejected or clamped per contract) |
| Date filter range | `startDate > endDate` | `startDate == endDate` | 93 days (`DAILY` trend) | 94 days (`DAILY` trend) |
| Monetary rounding | — | `0.10 + 0.20 == 0.30` | `100.00 / 3 == 33.33` | No `double` drift allowed |

---

## 6. Security Test Cases

| Test ID | Category | Test Case | Expected Result |
| :--- | :--- | :--- | :--- |
| `SEC-01` | **IDOR / Isolation** | User A calls `GET/PUT/DELETE /transactions/{userB_id}` | `404 Not Found`; User B's record unchanged |
| `SEC-02` | **IDOR / Isolation** | User A calls `GET/PUT/PATCH/DELETE /categories/{userB_id}` | `404 Not Found` |
| `SEC-03` | **IDOR / Isolation** | User A calls `GET/PUT/DELETE /budgets/{userB_id}` | `404 Not Found` |
| `SEC-04` | **IDOR (Create)** | User A posts transaction referencing User B's `categoryId` | `404`/`400`; rejected at service AND DB FK level |
| `SEC-05` | **Auth Bypass** | Call every protected endpoint without cookie | `401 Unauthorized` |
| `SEC-06` | **CSRF** | `POST /transactions` with valid session cookie but missing/wrong `X-XSRF-TOKEN` | `403 Forbidden` |
| `SEC-07` | **SQL Injection** | `search=' OR '1'='1' --` and `sort=id;DROP TABLE users;--` | Safely escaped / `400 VALIDATION_ERROR`; DB untouched |
| `SEC-08` | **XSS** | Save title `<script>alert(1)</script>` and render in React UI | Rendered as literal text; zero script execution |
| `SEC-09` | **CSV Injection** | Export transaction titled `=CMD|' /C calc'!A0` or `+1+1` | Prefixed with `'` in CSV (`'=CMD...`) |
| `SEC-10` | **Credential Safety** | Inspect DB `users.password_hash` and all API JSON responses | BCrypt hash (`$2a$`/`$2b$`) in DB; never serialized in JSON |
| `SEC-11` | **Email Enumeration** | Login with unknown email vs. wrong password | Identical `401 INVALID_CREDENTIALS` response message |
| `SEC-12` | **Session Fixation** | Capture session cookie before login, verify new session ID issued post-login | Session ID changes upon authentication |
| `SEC-13` | **Demo Boundary** | Non-demo user calls `POST /api/v1/demo/reset` | `403 FORBIDDEN` |
| `SEC-14` | **Rate Limiting** | Rapid burst of failed logins (> configured threshold) | `429 Too Many Requests` |
| `SEC-15` | **Mass Assignment** | Send `"role": "ADMIN"`, `"isDemo": false`, `"userId": 2` in register/profile/txn JSON | Ignored by DTO deserialization; cannot escalate |

---

## 7. Database Integrity Test Cases (Phase 3 MariaDB `11.4` Suite)
All database integrity tests run against isolated `spendwise_test` on MariaDB `11.4.14` (`127.0.0.1:3307`) with zero H2 or mock substitutions:
1. Spring context startup with MariaDB `11.4`.
2. Flyway `V1` and `V2` migrations applied cleanly to empty schema.
3. Flyway `validate()` succeeds on repeat execution.
4. Creation & persistence of all 5 entities (`User`, `DefaultCategoryTemplate`, `Category`, `Transaction`, `Budget`).
5. Unique email constraint violation (`uq_users_email`).
6. Duplicate `(user_id, type, name)` category constraint violation.
7. Duplicate `(user_id, category_id, budget_year, budget_month)` budget constraint violation.
8. Foreign key integrity rejection (non-existent `user_id` / `category_id`).
9. Cross-user category reference rejection (composite FK).
10. Income/expense type mismatch rejection (composite FK) + budget on `INCOME` category rejection.
11. Negative monetary amount rejection (`CHECK amount > 0`, `amount_limit > 0`).
12. Zero monetary amount rejection (`0.00`).
13. `DECIMAL(15,2)` precision & scale round-trip (`BigDecimal`).
14. User-scoped repository queries never leak another user's records.
15. Default category template count = `13` (`4` `INCOME`, `9` `EXPENSE`).
16. UTC millisecond timestamp persistence (`created_at`, `updated_at`).
17. Safe category deletion (`RESTRICT` blocks deleting referenced category; succeeds once unreferenced).
18. User deletion dependency behaviour (`RESTRICT` blocks deleting user with children; explicit child-first deletion `budgets -> transactions -> categories -> users` succeeds).
19. Database isolation (`spendwise` vs. `spendwise_test` verified via active `DATABASE()` metadata query).

**Phase 3 Execution Result (2026-12-29):** `mvnw.cmd -B clean verify` passed **16/16** tests (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` against MariaDB `11.4.14`:
- `MariaDbPersistenceIntegrationTest`: `11/11` (all schema, Flyway, precision, constraint, isolation, and child-first deletion tests)
- `SpendwiseBackendApplicationTests`: `1/1`
- Phase 2 regression tests (`DevStatusController*`): `4/4`
- Frontend: `npm run lint` (`EXIT=0`) and `npm run build` (`EXIT=0`)

**Phase 4 Execution Result (2026-12-29):** `mvnw.cmd -B clean verify` passed **43/43** tests (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` with Spring Security `7.1.4` against MariaDB `11.4.14` (`spendwise_test`):
- `AuthAndSecurityIntegrationTest`: `11/11` (registration, email normalization, BCrypt hashing, 13 cloned categories, concurrent duplicate race, login/generic failure, session fixation rotation, logout invalidation, expired session `401`, CSRF enforcement & rotation, profile retrieval/update, protected field rejection, cross-user isolation, password change + multi-session revocation, default-deny, headers, safe errors, login `429` rate limit)
- `RegistrationRollbackIntegrationTest`: `1/1` (atomic rollback on category persistence failure)
- `StrongPasswordValidatorTest`: `13/13` (complexity & 72-byte BCrypt limit)
- `InMemoryRateLimiterTest`: `2/2` (lockout, per-email isolation, reset, consume limit)
- Phase 3 regression (`MariaDbPersistenceIntegrationTest`): `11/11`
- Phase 2 regression (`DevStatusController*`): `4/4`
- `SpendwiseBackendApplicationTests`: `1/1`
- Live Tomcat E2E verification (`127.0.0.1:8080`, `dev` profile, `spendwise` DB): passed end-to-end with synthetic user cleaned up (`0` users, `0` categories left).
**Phase 5 Execution Result (2026-12-29):** `mvnw.cmd -B clean verify` passed **81/81** tests (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` + MariaDB `11.4.14` (`spendwise_test`):
- `CategoryAndTransactionApiIntegrationTest`: `5/5` (all 47 required category, transaction, precision, filtering, pagination, LIKE-escaping, concurrency, IDOR, CSRF, and safe-error scenarios)
- `MoneyUtilsTest`: `24/24` (BVA min/max/invalid decimal strings and formatting)
- Phase 2–4 regression suites: `52/52` (`AuthAndSecurityIntegrationTest` `11/11`, `RegistrationRollbackIntegrationTest` `1/1`, `StrongPasswordValidatorTest` `13/13`, `InMemoryRateLimiterTest` `5/5`, `ProductionSecurityValidatorTest` `5/5`, `MariaDbPersistenceIntegrationTest` `11/11`, `DevStatusController*` `5/5`, `SpendwiseBackendApplicationTests` `1/1`)
- Live two-account Tomcat E2E verification (`127.0.0.1:8080`, `dev` profile, `spendwise` DB) + `EXPLAIN` index check passed; synthetic accounts cleaned up (`0` leftover rows).
**Phase 6 Execution Result (2026-12-29):** `mvnw.cmd -B clean verify` passed **103/103** tests (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` + MariaDB `11.4.14` (`spendwise_test`):
- `Phase6ApiIntegrationTest`: `4/4` (health, budgets CRUD/calc/thresholds/copy/concurrent duplicate/archive/IDOR, dashboard/analytics/leap-year/large aggregates/zero-denominator, reports/CSV formula safety/Unicode/export limit/auth/CSRF)
- `DemoModeIntegrationTest`: `3/3` (isolation, synthetic seeding, restrictions, reset, expiry `401`, cleanup preserving real accounts, cap)
- `DemoRollbackIntegrationTest`: `1/1` (atomic rollback on seed failure)
- `BudgetCalculationUtilsTest`: `1/1` (79.99/80.00/100.00/100.01% boundaries)
- `CsvSanitizerTest`: `13/13` (formula injection, leading whitespace, RFC-4180, Unicode, trusted numeric/date columns)
- Phase 2–5 regression suites: `81/81`
- Live E2E (`127.0.0.1:8080`, `dev` profile, `spendwise` DB) + `EXPLAIN` covering-index check passed; synthetic accounts cleaned up (`0/0/0/0`).
- Frontend: `npm run lint` (`0` errors, `0` warnings) and `npm run build` (`vite v8.4.6`, passed).

**Phase 7 Execution Result (2026-12-29):**
- Backend regression: `mvnw.cmd -B clean verify` passed **103/103** tests (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS`).
- Frontend automated tests (`vitest run` + React Testing Library + `jsdom`): **5/5** test files, **20/20** tests passed (`format.test.js` `8/8`, `themeAndModal.test.jsx` `3/3`, `authAndRoutes.test.jsx` `2/2`, `pages.test.jsx` `5/5`, `csvAndDemo.test.jsx` `2/2`).
- Frontend quality: `npm run lint` (`0` errors, `0` warnings) and `npm run build` (`vite v8.4.6`, route-level code splitting verified).

---

## 8. Selenium WebDriver + TestNG Automation Plan
- **Pattern:** Page Object Model (`LoginPage`, `DashboardPage`, `TransactionsPage`, `CategoriesPage`, `BudgetsPage`, `ProfilePage`).
- **Driver Management:** Selenium Manager (bundled with Selenium 4.x) targeting installed Chrome (`chrome.exe`) in headless mode for CI and headed mode for local debugging.
- **Stable Locators:** Dedicated `data-testid` attributes on key buttons, inputs, KPIs, and rows (no brittle XPaths).
- **Planned Smoke & Regression Flows:**
  1. Register new user -> redirected to dashboard with `₹0.00` empty state.
  2. Login / invalid login error banner / logout.
  3. Launch Demo Mode -> verify Demo banner & populated INR charts.
  4. Add expense transaction -> verify appears in table and updates dashboard balance.
  5. Edit & delete transaction -> verify updated totals.
  6. Filter by category & date range + search keyword.
  7. Create custom category & verify available in transaction modal.
  8. Create monthly budget -> add expense pushing >= 80% (`WARNING`) and > 100% (`EXCEEDED`).
  9. Toggle Dark / Light theme -> verify persists after reload.
  10. Trigger CSV download and verify non-empty response.

---

## 9. Test Data & Environment Isolation
- Never use real financial data or personal bank exports in tests or demos.
- Use dedicated test schema (`spendwise_test`) or clean transaction rollbacks (`@Transactional`) for JUnit integration tests.
- Seed repeatable synthetic INR fixtures via builders/factory helpers in test source (`src/test/java`).
- Keep execution lightweight: run unit tests on every save/commit, integration + Newman + headless Selenium suites on PR/release gates.
