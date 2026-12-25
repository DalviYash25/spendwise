# Product Requirements Document (PRD) — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Product Name** | SpendWise — Smart Expense Management & Analytics System |
| **Project Owner** | Yash Ravindra Dalvi |
| **Document Version** | 1.0.0 |
| **Status** | Approved (with UDD-01–UDD-06 Architecture Corrections) |
| **Current Phase** | Phase 2 — Project Initialization and Development Foundation |
| **Target Release** | v1.0.0 (MVP) |
| **Default Currency** | INR (`₹`, ISO 4217: `INR`) |
| **Last Updated** | 2026-12-25 |

---

## 1. Product Overview

**SpendWise** is a full-stack personal expense management and financial analytics web application designed to help individuals track income, categorize expenses, enforce monthly category-wise budgets, visualize spending behavior, and export clean financial reports.

Built as an industry-oriented portfolio project, SpendWise demonstrates end-to-end engineering practices across Java 21, Spring Boot, Spring Security, Hibernate/JPA, MariaDB, React/Vite, automated testing (JUnit 5, Mockito, Postman/Newman, TestNG, Selenium WebDriver), and planned containerization/CI/CD (Docker, GitHub Actions).

### Core Value Proposition
- **Privacy-First & Zero Bank Coupling:** Manual transaction entry and synthetic demo data eliminate risky third-party banking credentials while keeping personal financial data strictly isolated per user.
- **Precision Financial Math:** Uses `DECIMAL(15,2)` in MariaDB and `java.math.BigDecimal` in Java to prevent binary floating-point rounding bugs common in naive expense trackers.
- **Actionable Insight Over Clutter:** Combines a clean SaaS dashboard, real-time budget utilization indicators, trend charts, period comparisons, and CSV reporting in a lightweight modular monolith.

---

## 2. Problem Statement

Many individuals—especially students, early-career professionals, and salaried employees in India—rely on fragmented spreadsheets, chat notes, or memory to track everyday UPI, card, bank transfer, and cash transactions. This leads to:

1. **Poor Visibility:** Difficulty answering basic monthly questions (*"How much did I spend on food vs. travel this month?"* or *"What is my true available balance?"*).
2. **Delayed Overspending Awareness:** Realizing a category budget was exceeded only after the month ends.
3. **Inconsistent Categorization:** Unstructured logs make filtering, trend comparison, and tax/expense review tedious.
4. **Heavyweight or Privacy-Invasive Alternatives:** Commercial apps often demand SMS/bank access, lock basic CSV exports behind subscriptions, or overwhelm users with irrelevant lending/ad clutter.

SpendWise solves these problems with a secure, self-hosted, single-user-isolated web application focused strictly on clarity, accuracy, and control.

---

## 3. Objectives

### Product Objectives
1. Enable users to record, edit, search, filter, and delete income and expense transactions in under 15 seconds.
2. Provide instant monthly category-wise budget tracking with clear `ON_TRACK`, `WARNING`, and `EXCEEDED` indicators.
3. Deliver accurate, real-time dashboard KPIs and analytics charts computed strictly from persisted user data (no fabricated statistics).
4. Support safe exploration through an isolated synthetic **Demo Mode** with realistic INR sample records.
5. Support portable financial records via filtered CSV exports.

### Engineering & Portfolio Objectives
1. Implement a cleanly layered modular monolithic architecture with clear separation of concerns.
2. Enforce strict user-level data isolation, secure session authentication, CSRF/CORS protection, and database-level integrity constraints.
3. Achieve comprehensive automated test coverage across unit, integration, API, database, security, and UI automation layers.
4. Keep local development lightweight enough for Intel Core i3-5005U / 12 GB RAM hardware without mandatory heavy infrastructure.
5. Maintain honest, versioned technical documentation and a repeatable CI/CD roadmap.

---

## 4. User Personas

### Persona 1: Aarav — Salaried Junior Software Engineer (Primary)
- **Age / Context:** 24, living in Pune/Mumbai, earns monthly salary in INR, pays rent, groceries, utilities, dining, and weekend travel mostly via UPI and cards.
- **Goals:** Stay within monthly budgets for discretionary categories, monitor savings rate, export monthly transactions to CSV for review.
- **Pain Points:** Small UPI payments add up silently; spreadsheets break on mobile.

### Persona 2: Priya — Final-Year Engineering Student
- **Age / Context:** 21, manages monthly allowance/stipend, hostel fees, books, transport, and subscriptions.
- **Goals:** Know remaining balance at a glance, avoid running out of allowance before month-end.
- **Pain Points:** Needs fast entry and simple visual charts, not complex accounting terminology.

### Persona 3: Recruiter / Hiring Manager / Technical Reviewer (Demo Mode User)
- **Age / Context:** Evaluating Yash Ravindra Dalvi's full-stack engineering portfolio.
- **Goals:** Explore the live UI, charts, budgets, filtering, and exports immediately without registering a personal account or entering real financial data.
- **Pain Points:** Empty dashboards make evaluation slow; needs realistic synthetic INR data and a clean reset mechanism.

---

## 5. Scope and Limitations

### 5.1 In Scope (MVP — v1.0.0)
- Email/password user registration, login, logout, and authenticated session management
- Isolated synthetic Demo Mode with sample INR data and reset capability
- User-owned default and custom income/expense categories (with archiving)
- Full transaction CRUD, keyword search, sorting, pagination, date range, category, type, and payment method filters
- Monthly category-wise budgets with utilization percentage, remaining balance, and overspending indicators
- Dashboard summary KPIs, recent transactions, category expense breakdown
- Analytics charts (monthly income vs. expense, category breakdown, spending trends, monthly summary, date range comparison)
- Filtered CSV export (formula-injection safe) and JSON summary reports
- User profile management, password change, INR currency default, light/dark/system theme preference

### 5.2 MVP+ (Optional Fast-Follow Within v1.0/v1.1)
- Copy budgets from a previous month to a target month (`FR-028`)
- Dedicated Demo Mode data reset endpoint (`FR-042`) — included in API contract to keep portfolio demos repeatable

### 5.3 Out of Scope (Future Enhancements — Post-v1.0)
| ID | Enhancement | Rationale for Deferral |
| :--- | :--- | :--- |
| `FE-001` | Live bank / UPI / SMS sync | Requires regulated APIs, security audits, and real PII handling |
| `FE-002` | Recurring / scheduled transactions | Requires scheduler/cron complexity not essential for MVP |
| `FE-003` | Receipt image/PDF uploads | Requires object storage or filesystem security hardening |
| `FE-004` | PDF report generation | CSV covers portable MVP export; PDF adds heavy rendering dependencies |
| `FE-005` | Multi-currency live FX conversion | Single-currency INR default keeps monetary math exact and transparent |
| `FE-006` | Savings goals & net-worth tracking | Separate domain model outside expense/budget MVP |
| `FE-007` | Email verification & forgot-password flow | Requires SMTP/email provider setup; planned for cloud deployment phase |
| `FE-008` | Multi-factor authentication (TOTP) | Valuable hardening once core auth & deployment stabilize |
| `FE-009` | Shared household / family wallets | Introduces multi-member RBAC outside single-user isolation scope |
| `FE-010` | Admin moderation dashboard | MVP serves individual users only (`ROLE_USER`) |

### 5.4 Known Limitations (v1.0)
- Single-node modular monolith; horizontal scaling requires externalizing session storage (e.g., Spring Session JDBC/Redis).
- Existing local XAMPP MariaDB `10.4.32` is end-of-life upstream and must **not** be treated as a supported production target. SpendWise targets **MariaDB `11.4 LTS`** from Phase 3 onward (with separate `spendwise` and `spendwise_test` databases).
- Currency formatting defaults to INR (`en-IN` grouping, e.g., `₹1,25,000.50`). Changing `preferred_currency` changes display metadata only—it does not convert historical transaction amounts.
- No offline-first PWA sync in MVP.

---

## 6. Functional Requirements

Total planned functional requirements: **42** (`FR-001` through `FR-042`).

### M1: Authentication & Access Control (`FR-001` – `FR-006`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-001` | MVP | Users can register a new account using full name, unique email address, and password meeting complexity rules (min 8 chars, upper, lower, digit, special char). |
| `FR-002` | MVP | Users can log in with email and password; credentials are verified against salted BCrypt hashes. Generic error messages prevent email enumeration. |
| `FR-003` | MVP | Authenticated users can log out, invalidating the server-side HTTP session and clearing the session cookie. |
| `FR-004` | MVP | Authenticated clients can query the current authenticated user context (`/auth/me`) to restore UI state after page reload. |
| `FR-005` | MVP | Every protected API endpoint requires an authenticated session; unauthenticated requests return `401 Unauthorized`. |
| `FR-006` | MVP | All user-owned records (`categories`, `transactions`, `budgets`, reports, analytics) are strictly scoped to the authenticated `user_id`; cross-user access attempts return `404 Not Found` or `403 Forbidden` without leaking existence. |

### M2: Dashboard (`FR-007` – `FR-011`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-007` | MVP | Display overall/period Total Income, Total Expenses, and Available Balance (`income - expenses`) formatted in INR using `BigDecimal` precision. |
| `FR-008` | MVP | Display Monthly Financial Summary (selected month income, expenses, net savings, savings rate percentage, transaction count). |
| `FR-009` | MVP | Display the N most recent transactions (default 5, configurable up to 20) with category, title, date, payment method, and signed amount. |
| `FR-010` | MVP | Display category-wise expense breakdown for the selected month with amount and percentage share (computed only from actual records). |
| `FR-011` | MVP | Allow switching the dashboard reporting month/year and display active budget alerts (`WARNING` / `EXCEEDED`). |

### M3: Transaction Management (`FR-012` – `FR-018`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-012` | MVP | Create an `INCOME` or `EXPENSE` transaction with positive `amount` (`> 0`, max 2 decimal places), `categoryId`, `title`, optional `description`, `transactionDate`, and `paymentMethod`. |
| `FR-013` | MVP | View paginated list of transactions with server-side sorting (date, amount, createdAt; safe allowlisted fields only). |
| `FR-014` | MVP | Edit any user-owned transaction, re-validating category ownership and type match. |
| `FR-015` | MVP | Delete any user-owned transaction with confirmation UI and immediate recalculation of dashboard/budget/analytics values. |
| `FR-016` | MVP | Search transactions case-insensitively by keyword across `title` and `description`. |
| `FR-017` | MVP | Filter transactions by inclusive `startDate` and `endDate` (validating `startDate <= endDate`). |
| `FR-018` | MVP | Filter transactions by `categoryId`, `type` (`INCOME`/`EXPENSE`), `paymentMethod`, and optional `minAmount`/`maxAmount` range. |

### M4: Category Management (`FR-019` – `FR-023`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-019` | MVP | Automatically provision a standard set of user-owned default income and expense categories during user registration (e.g., Salary, Freelance, Investment, Food & Dining, Rent, Groceries, Transport, Utilities, Healthcare, Shopping, Entertainment, Education). |
| `FR-020` | MVP | Users can create custom `INCOME` or `EXPENSE` categories with name, icon identifier, and hex color code. Duplicate names for the same user and type are rejected (case-insensitive). |
| `FR-021` | MVP | Users can edit a category's name, icon, and color. Changing `type` is disallowed once created to protect historical transaction integrity. |
| `FR-022` | MVP | Users can archive/unarchive categories (`PATCH`) so unused categories disappear from new-transaction selectors while preserving historical records; hard delete (`DELETE`) succeeds only when zero transactions and zero budgets reference the category. |
| `FR-023` | MVP | System rejects transactions referencing another user's category, an archived category (on new creation), or a mismatched type (`INCOME` txn with `EXPENSE` category and vice versa) at both service and database levels. |

### M5: Budget Management (`FR-024` – `FR-028`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-024` | MVP | Users can create a monthly budget limit (`> 0`) for an `EXPENSE` category and specific `(year, month)`. Only one budget per `(user, category, year, month)` is allowed. |
| `FR-025` | MVP | Users can edit the `amountLimit` or delete an existing budget. |
| `FR-026` | MVP | System dynamically calculates `spentAmount`, `remainingAmount` (`limit - spent`, can be negative when overspent), and `utilizationPercent` using `BigDecimal`. |
| `FR-027` | MVP | System assigns status indicators: `ON_TRACK` (`< alertThresholdPct`), `WARNING` (`>= alertThresholdPct` and `<= 100%`), and `EXCEEDED` (`> 100%`). Default `alertThresholdPct` is `80%` (user-configurable). |
| `FR-028` | MVP+ | Users can copy budgets from a source `(year, month)` to a target `(year, month)` without overwriting existing budgets in the target month (unless explicitly requested). |

### M6: Analytics (`FR-029` – `FR-033`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-029` | MVP | Provide monthly income vs. expense time-series data for a selectable window (e.g., last 6 or 12 months, or explicit date range), zero-filling months with no transactions. |
| `FR-030` | MVP | Provide category-wise spending (or income) totals and percentage distribution for a selected date range. |
| `FR-031` | MVP | Provide spending trend series supporting `DAILY` and `MONTHLY` granularity for a selected date range. |
| `FR-032` | MVP | Provide monthly financial summary metrics including total income, total expenses, net savings, savings rate, transaction count, average daily expense, and top expense category. |
| `FR-033` | MVP | Provide date range comparison returning current-period totals, previous-period totals, absolute delta, and percentage change (handling zero denominator safely as `null` / `N/A`, never `Infinity` or `NaN`). |

### M7: Reports (`FR-034` – `FR-036`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-034` | MVP | Export filtered transactions as downloadable UTF-8 CSV (`text/csv`) honoring the exact same filters as transaction search, with CSV formula-injection mitigation (prefixing cells starting with `=`, `+`, `-`, `@`, tab, or CR). |
| `FR-035` | MVP | Return filtered transaction report summary JSON (record count, total income, total expense, net cash flow, applied filters). |
| `FR-036` | MVP | Return monthly financial report JSON containing income/expense totals, category breakdown, and budget-vs-actual variance table. |

### M8: User Profile & Preferences (`FR-037` – `FR-039`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-037` | MVP | Users can view and update their full name, `themePreference` (`LIGHT`, `DARK`, `SYSTEM`), `budgetAlertThresholdPct` (`1–100`), and `preferredCurrency` (default `INR`). |
| `FR-038` | MVP | Users can change their password after verifying their current password; changing password rotates/invalidates other sessions and updates `updated_at`. |
| `FR-039` | MVP | Display non-sensitive account metadata (email, account creation date, demo-account badge) without ever returning `passwordHash`. |

### M9: Demo Mode (`FR-040` – `FR-042`)
| ID | Priority | Requirement |
| :--- | :--- | :--- |
| `FR-040` | MVP | Provide a dedicated "Try Demo Mode" action that authenticates visitors into an isolated synthetic demo user account (`is_demo = true`) with realistic generated email/session lifecycle. |
| `FR-041` | MVP | Seed demo accounts exclusively with clearly synthetic sample INR transactions, categories, and budgets spanning multiple months (zero real bank data or real PII). |
| `FR-042` | MVP+ | Provide a demo-only reset endpoint allowing demo users to restore the baseline synthetic dataset; block password changes on shared demo credentials (if shared) or isolate per-visitor demo accounts with automatic cleanup. |

---

## 7. Non-Functional Requirements

| Category | ID | Requirement | Target / Metric |
| :--- | :--- | :--- | :--- |
| **Security** | `NFR-001` | Password hashing | BCrypt (work factor 10–12; tuned for i3-5005U responsiveness) |
| **Security** | `NFR-002` | Transport & Cookie safety | `HttpOnly`, `SameSite=Lax`, `Secure` (prod HTTPS) session cookies |
| **Security** | `NFR-003` | Injection & XSS defense | Parameterized JPA queries only; strict output encoding; no `dangerouslySetInnerHTML`; CSP & security headers |
| **Security** | `NFR-004` | Secret management | All DB passwords/CORS origins/session secrets via env vars; zero hardcoded secrets |
| **Security** | `NFR-005` | Multi-tenant isolation | 100% of user-owned queries filter by authenticated `user_id` |
| **Accuracy** | `NFR-006` | Monetary precision | `DECIMAL(15,2)` in MariaDB; `java.math.BigDecimal` in Java; `RoundingMode.HALF_UP`; zero `float`/`double` |
| **Performance** | `NFR-007` | API response time (local) | p95 < 300 ms for CRUD, < 600 ms for dashboard/analytics on 10k rows/user |
| **Performance** | `NFR-008` | Hardware efficiency | Runs comfortably within < 1.5 GB total RAM (JVM + Vite + MariaDB) on Core i3-5005U |
| **Reliability** | `NFR-009` | Transactional integrity | `@Transactional` boundaries on multi-step writes; DB foreign keys & CHECK constraints |
| **Usability** | `NFR-010` | Responsive layout | Usable on Desktop (`1280px+`), Tablet (`768px`), and Mobile (`360px+`) |
| **Accessibility** | `NFR-011` | Contrast & semantics | WCAG 2.1 AA contrast (`>= 4.5:1` normal text), keyboard navigable forms, ARIA labels |
| **UX States** | `NFR-012` | Feedback completeness | Every async view implements loading skeleton, empty state, and actionable error state |
| **Maintainability** | `NFR-013` | Layered codebase | Clear package boundaries, DTO separation, global exception handling, OpenAPI/docs alignment |
| **Testability** | `NFR-014` | Automated testability | Independent unit tests, H2/MariaDB integration tests, repeatable Postman & Selenium suites |
| **Observability** | `NFR-015` | Structured logging | Request correlation ID, no PII/passwords/tokens in logs, safe generic error payloads |

---

## 8. User Stories

| Story ID | Linked FRs | User Story |
| :--- | :--- | :--- |
| `US-01` | `FR-001`, `FR-019` | As a new user, I want to register an account and immediately receive default income/expense categories so that I can log transactions without manual setup. |
| `US-02` | `FR-002`–`FR-004` | As a registered user, I want to securely sign in, stay authenticated on page refresh, and log out completely so that my financial data stays protected. |
| `US-03` | `FR-007`–`FR-011` | As a user, I want a dashboard showing total income, expenses, available balance, recent transactions, and category breakdown so that I grasp my finances in seconds. |
| `US-04` | `FR-012`, `FR-014`, `FR-015` | As a user, I want to add, edit, and delete income and expense transactions with exact INR amounts so that my ledger always reflects reality. |
| `US-05` | `FR-013`, `FR-016`–`FR-018` | As a user, I want to search, filter by date/category/type/payment method, and paginate transactions so that I can quickly find any historical record. |
| `US-06` | `FR-020`–`FR-023` | As a user, I want to create custom categories and archive old ones without losing past transaction history so that my reports remain accurate. |
| `US-07` | `FR-024`–`FR-028` | As a user, I want to set monthly category budgets and see utilization percentages and overspending warnings so that I adjust spending before month-end. |
| `US-08` | `FR-029`–`FR-033` | As a user, I want interactive income-vs-expense charts, trend lines, and period comparisons so that I identify habits and improve my savings rate. |
| `US-09` | `FR-034`–`FR-036` | As a user, I want to export filtered transactions as CSV and view monthly report summaries so that I can analyze or archive my data externally. |
| `US-10` | `FR-037`–`FR-039` | As a user, I want to toggle dark/light theme, customize my budget alert threshold, and change my password from my profile settings. |
| `US-11` | `FR-040`–`FR-042` | As a recruiter or first-time visitor, I want to launch Demo Mode with synthetic INR data and explore all features without creating an account. |

---

## 9. Module Acceptance Criteria

### M1 — Authentication
- Duplicate email registration returns `409 Conflict` with clear error code.
- Weak passwords fail validation (`400 Bad Request`) with field-level details.
- Valid login sets `HttpOnly` session cookie and returns safe user DTO (no `passwordHash`).
- Accessing any protected endpoint after logout returns `401 Unauthorized`.
- User A cannot read, update, or delete User B's categories, transactions, or budgets (verified by automated security tests).

### M2 — Dashboard
- Empty account displays `₹0.00` KPIs and helpful empty states (zero fabricated sample charts).
- Totals exactly equal SQL `SUM(amount)` using `BigDecimal` arithmetic.
- Recent transactions appear strictly in reverse chronological order (`transaction_date DESC, id DESC`).
- Category expense percentages sum accurately (tolerance `<= 0.05%` due to 2-decimal rounding).

### M3 — Transaction Management
- Rejects `amount <= 0`, `amount` with > 2 decimal places, blank `title`, missing `transactionDate`, invalid `paymentMethod`, or invalid/mismatched `categoryId`.
- Pagination metadata accurately returns `page`, `size`, `totalElements`, `totalPages`.
- Invalid sort column parameters are rejected or safely ignored (no SQL injection).
- Search (`search`) safely escapes SQL LIKE wildcards (`%`, `_`).

### M4 — Category Management
- Newly registered users immediately have seeded default categories for both `INCOME` and `EXPENSE`.
- Duplicate `(type, name)` (case-insensitive) for the same user returns `409 Conflict`.
- Creating a transaction with an `INCOME` category marked as `EXPENSE` returns `400 Bad Request`.
- Deleting a category referenced by transactions returns `409 Conflict` and guides the user to archive it instead.

### M5 — Budget Management
- Creating a budget on an `INCOME` category returns `400 Bad Request`.
- Creating a duplicate budget for the same `(categoryId, year, month)` returns `409 Conflict`.
- Utilization status transitions cleanly at boundaries: e.g., with `80%` threshold, `79.99%` -> `ON_TRACK`, `80.00%` -> `WARNING`, `100.00%` -> `WARNING`, `100.01%` -> `EXCEEDED`.
- Adding, editing, or deleting an `EXPENSE` transaction immediately updates matching budget utilization.

### M6 — Analytics
- Months with zero transactions in requested range are represented with `0.00` (no missing chart axes).
- Comparing against a previous period with `0.00` spend returns `percentageChange: null` (never `Infinity` or `NaN`).
- Every chart dataset strictly matches filtered database aggregates.

### M7 — Reports
- CSV downloads with `Content-Type: text/csv; charset=utf-8` and `Content-Disposition: attachment; filename="spendwise-transactions-YYYY-MM-DD.csv"`.
- A transaction title like `=SUM(A1:A2)` or `+cmd|...` is sanitized in CSV output so spreadsheets do not execute it as a formula.
- CSV export enforces a sane max row cap (e.g., 10,000 rows) to prevent memory spikes on low-end hardware.

### M8 — User Profile
- Changing password with incorrect `currentPassword` returns `400 Bad Request` / `401` per contract.
- Updating profile rejects unknown fields and validates `budgetAlertThresholdPct` in `1..100`.
- Theme preference persists across sessions and defaults cleanly to OS preference when set to `SYSTEM`.

### M9 — Demo Mode
- Demo dataset contains strictly synthetic data labeled clearly in the UI (`Demo Mode` banner).
- Demo mode cannot access any non-demo user's data.
- Password change on a shared demo account (if applicable) is rejected with `403 Forbidden`.
