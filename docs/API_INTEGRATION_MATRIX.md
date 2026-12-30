# API Integration Matrix — SpendWise (All 37 `/api/v1/` Endpoints)

| Attribute | Details |
| :--- | :--- |
| **System** | SpendWise — Smart Expense Management & Analytics System |
| **Phase** | Phase 8 — Full-Stack Integration Hardening |
| **Verification Date** | 2026-12-30 |
| **Verification Environment** | Vite same-origin proxy (`http://localhost:5173/api/v1`) → Spring Boot `4.1.4` (`:8080`) → MariaDB `11.4.14` (`127.0.0.1:3307`) |
| **Hardware** | Intel Core i3-5005U / 12 GB RAM (Windows 11, JDK `21.0.12.1`) |
| **Result** | **37 / 37 Verified Live** (plus automated MockMvc + MariaDB integration suites) |

---

## Complete 37-Endpoint Matrix

| # | Method | Path | Auth | CSRF | Key Params / Body | Response Format | Success | Error Cases Verified | Frontend Consumer | Live Status / Latency |
| :-: | :--- | :--- | :-: | :-: | :--- | :--- | :-: | :--- | :--- | :-: |
| 1 | `GET` | `/api/v1/health` | Public | No | — | `{ status, service, database, timestamp }` | `200` | `503` when DB unavailable | System / monitoring | PASS (`695.5ms` cold) |
| 2 | `GET` | `/api/v1/auth/csrf` | Public | No | — | `{ csrfToken, headerName }` + `XSRF-TOKEN` cookie | `200` | — | `apiClient.js` | PASS (`64.0ms`) |
| 3 | `POST` | `/api/v1/auth/register` | Public | Yes | `{ fullName, email, password }` | `AuthUserResponse` + `SPENDWISE_SESSION` | `201` | `400`, `403` (CSRF), `409` (dup email), `429` | `RegisterPage` | PASS (`1393.9ms` BCrypt+seed) |
| 4 | `POST` | `/api/v1/auth/login` | Public | Yes | `{ email, password }` | `AuthUserResponse` + rotated session/CSRF | `200` | `400`, `401`, `403`, `429` | `LoginPage` | PASS (`174.7ms`) |
| 5 | `POST` | `/api/v1/auth/logout` | Auth/Pub | Yes | — | Empty (`Max-Age=0` cookie) | `204` | `403` (CSRF) | `AppLayout`, `SettingsPage` | PASS (`46.6ms`) |
| 6 | `GET` | `/api/v1/auth/me` | Auth | No | — | `AuthUserResponse` | `200` | `401` | `AuthContext` | PASS (`31.8ms`) |
| 7 | `GET` | `/api/v1/profile` | Auth | No | — | `ProfileResponse` | `200` | `401` | `SettingsPage` | PASS (`49.8ms`) |
| 8 | `PUT` | `/api/v1/profile` | Auth | Yes | `{ fullName, preferredCurrency, themePreference, budgetAlertThresholdPct }` | `ProfileResponse` | `200` | `400`, `401`, `403` | `SettingsPage`, `AppLayout` | PASS (`189.1ms`) |
| 9 | `PUT` | `/api/v1/profile/password` | Auth (Std) | Yes | `{ currentPassword, newPassword, confirmPassword }` | Empty + revokes all sessions | `204` | `400`, `401`, `403` (Demo/CSRF) | `SettingsPage` | PASS (`505.8ms`) |
| 10 | `GET` | `/api/v1/categories` | Auth | No | `type?`, `includeArchived=false` | `CategoryResponse[]` | `200` | `401` | `CategoriesPage`, modals | PASS (`154.4ms`) |
| 11 | `GET` | `/api/v1/categories/{id}` | Auth | No | Path `id` | `CategoryResponse` | `200` | `401`, `404` (IDOR) | `categoryService` | PASS (`43.6ms`) |
| 12 | `POST` | `/api/v1/categories` | Auth | Yes | `{ name, type, icon, colorHex }` | `CategoryResponse` | `201` | `400`, `401`, `403`, `409` (dup) | `CategoryModal` | PASS (`140.1ms`) |
| 13 | `PUT` | `/api/v1/categories/{id}` | Auth | Yes | `{ name, icon, colorHex }` | `CategoryResponse` | `200` | `400`, `401`, `403`, `404`, `409` | `CategoryModal` | PASS (`127.9ms`) |
| 14 | `PATCH` | `/api/v1/categories/{id}/archive` | Auth | Yes | `{ archived }` | `CategoryResponse` | `200` | `400`, `401`, `403`, `404` | `CategoriesPage` | PASS (`54.0ms`) |
| 15 | `DELETE` | `/api/v1/categories/{id}` | Auth | Yes | Path `id` | Empty | `204` | `401`, `403`, `404`, `409` (default/ref) | `CategoriesPage` | PASS (`61.5ms`) |
| 16 | `GET` | `/api/v1/transactions` | Auth | No | `page`, `size`, `sort`, `search`, `type`, `categoryId`, `paymentMethod`, `startDate`, `endDate`, `minAmount`, `maxAmount` | `PageResponse<TransactionResponse>` | `200` | `400` (sort/range), `401` | `TransactionsPage` | PASS (`197.9ms`) |
| 17 | `GET` | `/api/v1/transactions/{id}` | Auth | No | Path `id` | `TransactionResponse` | `200` | `401`, `404` (IDOR) | `transactionService` | PASS (`34.3ms`) |
| 18 | `POST` | `/api/v1/transactions` | Auth | Yes | `{ categoryId, type, amount, title, description?, transactionDate, paymentMethod }` | `TransactionResponse` | `201` | `400`, `401`, `403`, `404` | `TransactionModal` | PASS (`164.8ms`) |
| 19 | `PUT` | `/api/v1/transactions/{id}` | Auth | Yes | Same as `POST` | `TransactionResponse` | `200` | `400`, `401`, `403`, `404` | `TransactionModal` | PASS (`46.2ms`) |
| 20 | `DELETE` | `/api/v1/transactions/{id}` | Auth | Yes | Path `id` | Empty | `204` | `401`, `403`, `404` | `TransactionsPage` | PASS (`51.1ms`) |
| 21 | `GET` | `/api/v1/budgets` | Auth | No | `year?`, `month?` | `BudgetListResponse` | `200` | `400`, `401` | `BudgetsPage` | PASS (`80.2ms`) |
| 22 | `GET` | `/api/v1/budgets/{id}` | Auth | No | Path `id` | `BudgetItemResponse` | `200` | `401`, `404` (IDOR) | `budgetService` | PASS (`37.5ms`) |
| 23 | `POST` | `/api/v1/budgets` | Auth | Yes | `{ categoryId, budgetYear, budgetMonth, amountLimit }` | `BudgetItemResponse` | `201` | `400`, `401`, `403`, `409` (dup) | `BudgetModal` | PASS (`133.7ms`, exact `EXCEEDED`) |
| 24 | `PUT` | `/api/v1/budgets/{id}` | Auth | Yes | `{ amountLimit }` | `BudgetItemResponse` | `200` | `400`, `401`, `403`, `404` | `BudgetModal` | PASS (`70.0ms`) |
| 25 | `DELETE` | `/api/v1/budgets/{id}` | Auth | Yes | Path `id` | Empty | `204` | `401`, `403`, `404` | `BudgetsPage` | PASS (`52.2ms`) |
| 26 | `POST` | `/api/v1/budgets/copy` | Auth | Yes | `{ sourceYear, sourceMonth, targetYear, targetMonth, overwriteExisting }` | `CopyBudgetsResponse` | `200` | `400`, `401`, `403` | `CopyBudgetsModal` | PASS (`120.1ms`) |
| 27 | `GET` | `/api/v1/dashboard/summary` | Auth | No | `year?`, `month?`, `recentLimit=5` | `DashboardSummaryResponse` | `200` | `400`, `401` | `DashboardPage` | PASS (`120.3ms`) |
| 28 | `GET` | `/api/v1/analytics/income-vs-expense` | Auth | No | `months?`, `startDate?`, `endDate?` | `IncomeVsExpenseResponse` | `200` | `400`, `401` | `DashboardPage`, `AnalyticsPage` | PASS (`60.8ms`) |
| 29 | `GET` | `/api/v1/analytics/category-breakdown` | Auth | No | `type=EXPENSE`, `startDate?`, `endDate?` | `CategoryBreakdownResponse` | `200` | `400`, `401` | `AnalyticsPage` | PASS (`45.0ms`) |
| 30 | `GET` | `/api/v1/analytics/spending-trends` | Auth | No | `granularity`, `type`, `startDate?`, `endDate?` | `SpendingTrendsResponse` | `200` | `400`, `401` | `AnalyticsPage` | PASS (`64.5ms`, 29 leap-day pts) |
| 31 | `GET` | `/api/v1/analytics/monthly-summary` | Auth | No | `year?`, `month?` | `MonthlySummaryResponse` | `200` | `400`, `401` | `AnalyticsPage` | PASS (`30.6ms`) |
| 32 | `GET` | `/api/v1/analytics/compare` | Auth | No | `currentStart`, `currentEnd`, `previousStart`, `previousEnd` | `PeriodCompareResponse` | `200` | `400`, `401` | `AnalyticsPage` | PASS (`31.2ms`, `null` zero-base) |
| 33 | `GET` | `/api/v1/reports/monthly` | Auth | No | `year?`, `month?` | `MonthlyReportResponse` | `200` | `400`, `401` | `ReportsPage` | PASS (`83.1ms`) |
| 34 | `GET` | `/api/v1/reports/transactions/summary` | Auth | No | Same filter keys as transactions | `TransactionReportSummaryResponse` | `200` | `400`, `401` | `ReportsPage` | PASS (`46.8ms`) |
| 35 | `GET` | `/api/v1/reports/transactions/export` | Auth | No | Same filter keys; `Accept: text/csv` | UTF-8 formula-safe CSV bytes | `200` | `400` (max rows / Blob decoded), `401` | `TransactionsPage`, `ReportsPage` | PASS (`49.6ms`, `247` bytes) |
| 36 | `POST` | `/api/v1/auth/demo` | Public | Yes | — | `AuthUserResponse` (`isDemo: true`) | `201` | `403` (disabled/CSRF), `429` (rate/cap) | `LandingPage`, `LoginPage`, `PublicLayout` | PASS (`425.3ms`) |
| 37 | `POST` | `/api/v1/demo/reset` | Auth (Demo) | Yes | — | `DemoResetResponse` | `200` | `401`, `403` (non-demo/CSRF) | `DemoBanner` | PASS (`451.4ms`, `59` txns, `6` budgets) |

*(Note: Dev-only smoke check `GET /api/dev/status` is intentionally separate from the 37 `/api/v1/` contract endpoints and remains fail-closed under `@Profile("dev & !prod")` + opt-in property.)*

---

## Contract Verification Highlights

- **Exact Money Strings:** All monetary fields serialize and deserialize strictly as two-decimal JSON strings (e.g., `"50000.00"`, `"10000.01"`, `"39999.99"`).
- **Date Formats:** ISO-8601 `YYYY-MM-DD` verified across leap-year `2024-02-29` (`29` daily trend points returned for February 2024).
- **Pagination Metadata:** `PageResponse<TransactionResponse>` fields (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`) match `TransactionsPage` and `Pagination`.
- **Standardized Errors:** `ApiError` (`code`, `message`, `traceId`, `fieldErrors`) handled uniformly across JSON endpoints **and** decoded from `Blob` payloads on CSV export failures (`DEF-05`).
