# Budget, Dashboard, Analytics & Reports APIs — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Document Version** | 1.0.0 |
| **Phase** | Phase 6 — Dashboard, Budget Management, Analytics, Reports & Demo APIs |
| **Base Path** | `/api/v1` |
| **Last Updated** | 2026-12-29 |

---

## 1. Implemented Endpoints (Phase 6 — 16 Non-Demo Endpoints + Health)

| # | Method | Path | Auth | Success |
| :-: | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/api/v1/health` | Public | `200 OK` / `503` |
| 22 | `GET` | `/api/v1/budgets` | Auth | `200 OK` |
| 23 | `GET` | `/api/v1/budgets/{id}` | Auth | `200 OK` |
| 24 | `POST` | `/api/v1/budgets` | Auth + CSRF | `201 Created` |
| 25 | `PUT` | `/api/v1/budgets/{id}` | Auth + CSRF | `200 OK` |
| 26 | `DELETE` | `/api/v1/budgets/{id}` | Auth + CSRF | `204 No Content` |
| 27 | `POST` | `/api/v1/budgets/copy` | Auth + CSRF | `200 OK` |
| 28 | `GET` | `/api/v1/dashboard/summary` | Auth | `200 OK` |
| 29 | `GET` | `/api/v1/analytics/income-vs-expense` | Auth | `200 OK` |
| 30 | `GET` | `/api/v1/analytics/category-breakdown` | Auth | `200 OK` |
| 31 | `GET` | `/api/v1/analytics/spending-trends` | Auth | `200 OK` |
| 32 | `GET` | `/api/v1/analytics/monthly-summary` | Auth | `200 OK` |
| 33 | `GET` | `/api/v1/analytics/compare` | Auth | `200 OK` |
| 34 | `GET` | `/api/v1/reports/transactions/export` | Auth | `200 OK` (`text/csv`) |
| 35 | `GET` | `/api/v1/reports/transactions/summary` | Auth | `200 OK` |
| 36 | `GET` | `/api/v1/reports/monthly` | Auth | `200 OK` |

---

## 2. Exact Financial Formulas & Rounding Rules

All calculations use `java.math.BigDecimal`, MariaDB `DECIMAL(15,2)` columns (with unrestricted aggregate `SUM` precision), and serialize monetary amounts as fixed two-decimal JSON strings (e.g., `"1250.50"`, `"-500.50"`, `"19999999999999.98"`).

- **Date boundaries (monthly):** Half-open interval `[YYYY-MM-01, nextMonth-01)` — handles 28/29/30/31-day months, leap years (e.g., `2024-02-29`), and Dec→Jan transitions without double-counting.
- **Budget formulas:**
  - `remainingAmount = amountLimit - spentAmount` *(negative when overspent)*
  - `overspentAmount = max(0.00, spentAmount - amountLimit)`
  - `utilizationPercent = spentAmount × 100 ÷ amountLimit` *(`scale=2, RoundingMode.HALF_UP`; may exceed `100.00`)*
  - `status`: `< alertThresholdPct` → `ON_TRACK`, `>= alertThresholdPct && <= 100.00` → `WARNING`, `> 100.00` → `EXCEEDED`
- **Dashboard separation:**
  - `allTime.totalIncome`, `allTime.totalExpense`, `allTime.availableBalance`: **all-time cumulative records**.
  - `monthlySummary.income`, `monthlySummary.expense`, `monthlySummary.netSavings`, `monthlySummary.savingsRatePercent`: **selected month only** (`savingsRatePercent` is `null` when monthly income is `"0.00"`).
- **Analytics:**
  - `averageDailyExpense = monthlyExpense ÷ daysInMonth` *(`scale=2, HALF_UP`; divides by `29` in leap Feb 2024)*
  - `compare` percentage change: `delta × 100 ÷ |previous|` *(`scale=2, HALF_UP`)*; returns `null` when `previous == 0.00` (never `Infinity` or `NaN`).
- **Concrete Verified Examples:**
  - Limit `"4000.00"`, Spent `"4500.50"` → `remaining "-500.50"`, `overspent "500.50"`, `utilization "112.51"`, `status EXCEEDED`.
  - Income `"60000.00"`, Expense `"4500.50"` → `netSavings "55499.50"`, `savingsRatePercent "92.50"`.
  - Leap-year Feb 2024 expense `"290.00"` → `averageDailyExpense "10.00"` (`290.00 / 29`).
  - Two `"9999999999999.99"` income rows → aggregate `"19999999999999.98"` (never capped by single-row `DECIMAL(15,2)` limit).

---

## 3. Budget Business Rules
- Owned by authenticated user (`SecurityContext` principal ID).
- Only eligible active `EXPENSE` categories allowed on creation (`INCOME` → `400 BUSINESS_RULE_VIOLATION`, archived → `400`, foreign/missing → `404`).
- Unique per `(user_id, category_id, budget_year, budget_month)` (`409 CONFLICT` on duplicate and concurrent race via `uq_budgets_user_cat_period`).
- Archived categories retain historical budgets (`categoryArchived: true`).
- Deleting a budget never deletes transactions.
- `POST /api/v1/budgets/copy` skips archived target categories and supports `overwriteExisting`.

---

## 4. CSV Export Format & Formula-Injection Safety
- Endpoint: `GET /api/v1/reports/transactions/export` (reuses `TransactionSpecification` & filter validation).
- Headers: `Content-Type: text/csv;charset=UTF-8`, `Content-Disposition: attachment; filename="spendwise-transactions-YYYY-MM-DD.csv"`.
- Columns: `Date,Type,Category,Title,Payment Method,Amount (INR),Description`.
- Row limit: configurable `spendwise.reports.max-export-rows` (default `10000`; returns `400 BUSINESS_RULE_VIOLATION` when exceeded). Export fetches rows in `500`-row chunks.
- Formula-injection neutralization (`CsvSanitizer`): user-controlled text columns (`Category`, `Title`, `Description`) prefix `'` if the cell starts with `=`, `+`, `-`, `@`, `\t`, `\r`, `\n`, or leading whitespace followed by `=`, `+`, `-`, `@`. Trusted columns (`Date`, `Type`, `Payment Method`, `Amount (INR)`) remain untouched.
- RFC-4180 quoting escapes `,`, `"`, `\r`, and `\n` while preserving UTF-8 Unicode text.

---

## 5. Health Endpoint Responsibilities
- Public liveness/readiness check: `GET /api/v1/health` returns aggregate `{ "status", "service", "database", "timestamp" }` (`200 OK` when DB responds to `connection.isValid(2)`, `503 Service Unavailable` otherwise).
- Exposes zero credentials, JDBC URLs, stack traces, filesystem paths, or internal metadata.
- Phase 2 `/api/dev/status` remains separate, fail-closed, and restricted to `@Profile("dev & !prod")` + `spendwise.dev.status-endpoint.enabled=true`. No extra Actuator endpoints are exposed.

---

## 6. Query & Index Verification (`EXPLAIN` on MariaDB `11.4.14`)
- `sumByTypeForUserInRange`: uses covering index **`idx_txn_user_type_date_amount`** (`type=ref`, `Extra=Using where; Using index`).
- `sumByCategoryForUserInRange`: uses **`idx_txn_user_type_date_amount`** (`type=range`, `rows=9`, `Using index condition`).
- `findByDemoTrueAndCreatedAtBefore`: uses **`idx_users_demo_created`** (`type=range`, `rows=1`, `Using index condition`).
