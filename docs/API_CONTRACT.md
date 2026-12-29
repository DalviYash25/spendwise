# REST API Contract — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Base Path** | `/api/v1` |
| **Protocol** | HTTP/1.1 (Dev), HTTPS/TLS 1.2+ (Prod) |
| **Content Type** | `application/json; charset=utf-8` (CSV export: `text/csv; charset=utf-8`) |
| **Authentication** | Session cookie `SPENDWISE_SESSION` (`HttpOnly`, `SameSite=Lax`, `Secure` in prod) |
| **CSRF Protection** | Header `X-XSRF-TOKEN` matching `XSRF-TOKEN` cookie on `POST`/`PUT`/`PATCH`/`DELETE` |
| **Total Versioned Endpoints** | **37** endpoints under `/api/v1/` |
| **Document Version** | 1.1.0 |
| **Last Updated** | 2026-12-29 |

> **Infrastructure Endpoint (Non-versioned, not counted in the 37 business endpoints):** Spring Boot Actuator `/actuator/health` may be enabled for container readiness checks in Phase 10, exposing only aggregate health status without internal details.

---

## 1. Global Conventions

### 1.1 Monetary Values & Dates
- **Money:** Serialized as fixed two-decimal **JSON strings** (e.g., `"1250.50"`, `"-450.00"`) derived from Java `BigDecimal` (`RoundingMode.HALF_UP`) and persisted as `DECIMAL(15,2)` to prevent JavaScript IEEE-754 floating-point drift (**Approved — `UDD-02`**).
- **Dates:** ISO-8601 local calendar date `YYYY-MM-DD` (e.g., `"2026-12-25"`).
- **Timestamps:** ISO-8601 UTC instant `YYYY-MM-DDTHH:mm:ss.SSSZ`.
- **Currency:** Default `INR`. Display formatting (`₹1,25,000.50`) is performed on the frontend using `en-IN` locale.

### 1.2 Standard Pagination Wrapper (`PageResponse<T>`)
```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 142,
  "totalPages": 8,
  "first": true,
  "last": false
}
```
- `page`: 0-based index (default `0`, min `0`)
- `size`: items per page (default `20`, min `1`, max `100`)
- `sort`: allowlisted field + direction, e.g., `transactionDate,desc`

### 1.3 Standard Error Format (`ApiError`)
All `4xx` / `5xx` responses return:
```json
{
  "timestamp": "2026-12-25T08:15:30.124Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed.",
  "path": "/api/v1/transactions",
  "traceId": "8f2a9c4b1e7d",
  "fieldErrors": [
    { "field": "amount", "message": "Amount must be greater than 0 with at most 2 decimal places." }
  ]
}
```
*(No stack traces, SQL errors, or internal class names are ever exposed.)*

### 1.4 Standard Error Codes & HTTP Statuses
| HTTP Status | `code` | When Used |
| :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | Failed Bean Validation, invalid query params, invalid date range (`startDate > endDate`) |
| `400` | `BUSINESS_RULE_VIOLATION` | Category type mismatch, archived category on new txn, budget on `INCOME` category, invalid sort field |
| `401` | `UNAUTHENTICATED` | Missing/expired session on protected endpoint |
| `401` | `INVALID_CREDENTIALS` | Wrong email/password (generic message prevents enumeration) |
| `403` | `FORBIDDEN` | CSRF token missing/invalid, non-demo user calling `/demo/reset`, password change blocked on shared demo |
| `404` | `RESOURCE_NOT_FOUND` | Record does not exist OR belongs to another user (prevents ID enumeration) |
| `409` | `CONFLICT` | Duplicate email, duplicate `(type, name)` category, duplicate monthly budget, deleting category in use |
| `429` | `RATE_LIMIT_EXCEEDED` | Too many auth/demo requests from client IP |
| `500` | `INTERNAL_SERVER_ERROR` | Unexpected server failure (safe generic message + `traceId`) |

---

## 2. Endpoint Index (37 Total)

| # | Method | Path | Auth | Module | Status |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/api/v1/health` | Public | System | **Implemented (Phase 6)** |
| 2 | `GET` | `/api/v1/auth/csrf` | Public | Auth | **Implemented (Phase 4)** |
| 3 | `POST` | `/api/v1/auth/register` | Public | Auth | **Implemented (Phase 4)** |
| 4 | `POST` | `/api/v1/auth/login` | Public | Auth | **Implemented (Phase 4)** |
| 5 | `POST` | `/api/v1/auth/logout` | Auth | Auth | **Implemented (Phase 4)** |
| 6 | `GET` | `/api/v1/auth/me` | Auth | Auth | **Implemented (Phase 4)** |
| 7 | `POST` | `/api/v1/auth/demo` | Public | Auth / Demo | **Implemented (Phase 6)** |
| 8 | `GET` | `/api/v1/profile` | Auth | Profile | **Implemented (Phase 4)** |
| 9 | `PUT` | `/api/v1/profile` | Auth | Profile | **Implemented (Phase 4)** |
| 10 | `PUT` | `/api/v1/profile/password` | Auth | Profile | **Implemented (Phase 4)** |
| 11 | `GET` | `/api/v1/categories` | Auth | Categories | **Implemented (Phase 5)** |
| 12 | `GET` | `/api/v1/categories/{id}` | Auth | Categories | **Implemented (Phase 5)** |
| 13 | `POST` | `/api/v1/categories` | Auth | Categories | **Implemented (Phase 5)** |
| 14 | `PUT` | `/api/v1/categories/{id}` | Auth | Categories | **Implemented (Phase 5)** |
| 15 | `PATCH` | `/api/v1/categories/{id}/archive` | Auth | Categories | **Implemented (Phase 5)** |
| 16 | `DELETE` | `/api/v1/categories/{id}` | Auth | Categories | **Implemented (Phase 5)** |
| 17 | `GET` | `/api/v1/transactions` | Auth | Transactions | **Implemented (Phase 5)** |
| 18 | `GET` | `/api/v1/transactions/{id}` | Auth | Transactions | **Implemented (Phase 5)** |
| 19 | `POST` | `/api/v1/transactions` | Auth | Transactions | **Implemented (Phase 5)** |
| 20 | `PUT` | `/api/v1/transactions/{id}` | Auth | Transactions | **Implemented (Phase 5)** |
| 21 | `DELETE` | `/api/v1/transactions/{id}` | Auth | Transactions | **Implemented (Phase 5)** |
| 22 | `GET` | `/api/v1/budgets` | Auth | Budgets | **Implemented (Phase 6)** |
| 23 | `GET` | `/api/v1/budgets/{id}` | Auth | Budgets | **Implemented (Phase 6)** |
| 24 | `POST` | `/api/v1/budgets` | Auth | Budgets | **Implemented (Phase 6)** |
| 25 | `PUT` | `/api/v1/budgets/{id}` | Auth | Budgets | **Implemented (Phase 6)** |
| 26 | `DELETE` | `/api/v1/budgets/{id}` | Auth | Budgets | **Implemented (Phase 6)** |
| 27 | `POST` | `/api/v1/budgets/copy` | Auth | Budgets (MVP+) | **Implemented (Phase 6)** |
| 28 | `GET` | `/api/v1/dashboard/summary` | Auth | Dashboard | **Implemented (Phase 6)** |
| 29 | `GET` | `/api/v1/analytics/income-vs-expense` | Auth | Analytics | **Implemented (Phase 6)** |
| 30 | `GET` | `/api/v1/analytics/category-breakdown` | Auth | Analytics | **Implemented (Phase 6)** |
| 31 | `GET` | `/api/v1/analytics/spending-trends` | Auth | Analytics | **Implemented (Phase 6)** |
| 32 | `GET` | `/api/v1/analytics/monthly-summary` | Auth | Analytics | **Implemented (Phase 6)** |
| 33 | `GET` | `/api/v1/analytics/compare` | Auth | Analytics | **Implemented (Phase 6)** |
| 34 | `GET` | `/api/v1/reports/transactions/export` | Auth | Reports | **Implemented (Phase 6)** |
| 35 | `GET` | `/api/v1/reports/transactions/summary` | Auth | Reports | **Implemented (Phase 6)** |
| 36 | `GET` | `/api/v1/reports/monthly` | Auth | Reports | **Implemented (Phase 6)** |
| 37 | `POST` | `/api/v1/demo/reset` | Auth (Demo Only) | Demo (MVP+) | **Implemented (Phase 6)** |

---

## 3. Detailed Endpoint Specifications

### 3.1 System & CSRF

#### 1. `GET /api/v1/health` (Public)
- **Purpose:** Verify API and database connectivity.
- **200 OK:**
```json
{ "status": "UP", "service": "spendwise-api", "database": "UP", "timestamp": "2026-12-25T08:15:30.124Z" }
```

#### 2. `GET /api/v1/auth/csrf` (Public)
- **Purpose:** Bootstrap `XSRF-TOKEN` cookie for SPA mutating requests.
- **200 OK:** `{ "csrfToken": "<token>", "headerName": "X-XSRF-TOKEN" }`

---

### 3.2 Authentication (`/api/v1/auth`)

#### 3. `POST /api/v1/auth/register` (Public, Rate Limited)
- **Validation:** `fullName` (2–100 chars, not blank), `email` (valid email, max 150), `password` (8–72 chars, >=1 upper, >=1 lower, >=1 digit, >=1 special).
- **Side Effects:** Normalizes email, hashes password with BCrypt, creates user, clones active `default_category_templates` into `categories`, initializes authenticated session (rotates session ID).
- **Request:**
```json
{ "fullName": "Aarav Kulkarni", "email": "aarav@example.com", "password": "Strong@Password1" }
```
- **201 Created:**
```json
{
  "id": 1,
  "fullName": "Aarav Kulkarni",
  "email": "aarav@example.com",
  "preferredCurrency": "INR",
  "themePreference": "SYSTEM",
  "budgetAlertThresholdPct": 80,
  "isDemo": false,
  "createdAt": "2026-12-25T08:15:30.124Z"
}
```
- **Errors:** `400 VALIDATION_ERROR`, `409 CONFLICT` (email already exists), `429 RATE_LIMIT_EXCEEDED`.

#### 4. `POST /api/v1/auth/login` (Public, Rate Limited)
- **Request:** `{ "email": "aarav@example.com", "password": "Strong@Password1" }`
- **200 OK:** Same safe user DTO as `/register`. Sets `Set-Cookie: SPENDWISE_SESSION=...; HttpOnly; SameSite=Lax`.
- **Errors:** `400 VALIDATION_ERROR`, `401 INVALID_CREDENTIALS`, `429 RATE_LIMIT_EXCEEDED`.

#### 5. `POST /api/v1/auth/logout` (Auth)
- **Effect:** Invalidates server session, clears `SPENDWISE_SESSION` cookie.
- **204 No Content**

#### 6. `GET /api/v1/auth/me` (Auth)
- **200 OK:** Current authenticated safe user DTO.
- **Errors:** `401 UNAUTHENTICATED`.

#### 7. `POST /api/v1/auth/demo` (Public, Rate Limited)
- **Effect:** Provisions a temporary, isolated synthetic demo user (`isDemo: true`) per visitor (**Approved — `UDD-04`**) seeded with 6 months of realistic synthetic INR transactions, default categories, and monthly budgets, with automatic expiry and cleanup. No real bank or PII data.
- **201 Created:** Safe user DTO with `"isDemo": true`.
- **Errors:** `403 FORBIDDEN` (if `APP_DEMO_ENABLED=false`), `429 RATE_LIMIT_EXCEEDED`.

---

### 3.3 Profile & Preferences (`/api/v1/profile`)

#### 8. `GET /api/v1/profile` (Auth)
- **200 OK:** Full non-sensitive user profile (never includes `passwordHash`).

#### 9. `PUT /api/v1/profile` (Auth)
- **Validation:** `fullName` (2–100 chars), `preferredCurrency` (`INR|USD|EUR|GBP`), `themePreference` (`LIGHT|DARK|SYSTEM`), `budgetAlertThresholdPct` (`1..100`).
- **Request:**
```json
{
  "fullName": "Aarav Kulkarni",
  "preferredCurrency": "INR",
  "themePreference": "DARK",
  "budgetAlertThresholdPct": 85
}
```
- **200 OK:** Updated profile DTO.

#### 10. `PUT /api/v1/profile/password` (Auth)
- **Validation:** `currentPassword` (not blank), `newPassword` (8–72 chars, complexity rules, must differ from current), `confirmPassword` (must match `newPassword`).
- **204 No Content**
- **Errors:** `400 VALIDATION_ERROR`, `400 BUSINESS_RULE_VIOLATION` (incorrect current password or same password), `403 FORBIDDEN` (if demo policy blocks password change).

---

### 3.4 Categories (`/api/v1/categories`)

#### 11. `GET /api/v1/categories` (Auth)
- **Query Params:** `type` (`INCOME|EXPENSE`, optional), `includeArchived` (boolean, default `false`).
- **200 OK:** Array of category DTOs scoped to current user, sorted by `type ASC, name ASC`.

#### 12. `GET /api/v1/categories/{id}` (Auth)
- **200 OK:** Single category DTO.
- **Errors:** `404 RESOURCE_NOT_FOUND` (missing or owned by another user).

#### 13. `POST /api/v1/categories` (Auth)
- **Validation:** `name` (2–60 chars, trimmed), `type` (`INCOME|EXPENSE`), `icon` (max 40, allowlisted pattern `^[a-z0-9-]+$`), `colorHex` (`^#[0-9A-Fa-f]{6}$`).
- **Request:**
```json
{ "name": "Subscriptions", "type": "EXPENSE", "icon": "repeat", "colorHex": "#6366F1" }
```
- **201 Created:**
```json
{
  "id": 14,
  "name": "Subscriptions",
  "type": "EXPENSE",
  "icon": "repeat",
  "colorHex": "#6366F1",
  "isDefault": false,
  "isArchived": false,
  "createdAt": "2026-12-25T08:20:00.000Z",
  "updatedAt": "2026-12-25T08:20:00.000Z"
}
```
- **Errors:** `400 VALIDATION_ERROR`, `409 CONFLICT` (duplicate `(type, name)` for user).

#### 14. `PUT /api/v1/categories/{id}` (Auth)
- **Note:** `type` is **immutable** and ignored/rejected if changed.
- **Request:** `{ "name": "Digital Subscriptions", "icon": "credit-card", "colorHex": "#4F46E5" }`
- **200 OK:** Updated category DTO.
- **Errors:** `404 RESOURCE_NOT_FOUND`, `409 CONFLICT`.

#### 15. `PATCH /api/v1/categories/{id}/archive` (Auth)
- **Request:** `{ "archived": true }`
- **200 OK:** Updated category DTO.

#### 16. `DELETE /api/v1/categories/{id}` (Auth)
- **Rule:** Deletes permanently **only** if it is a custom category (`isDefault = false`) and zero transactions and zero budgets reference it. Default categories cannot be hard-deleted (archive instead).
- **204 No Content**
- **Errors:** `404 RESOURCE_NOT_FOUND`, `409 CONFLICT` (default category or category has linked transactions/budgets; archive instead).

---

### 3.5 Transactions (`/api/v1/transactions`)

#### 17. `GET /api/v1/transactions` (Auth)
- **Query Params:**
  - `page` (int, default `0`), `size` (int, default `20`, max `100`)
  - `sort` (allowlist: `transactionDate`, `amount`, `createdAt`, `title`; default `transactionDate,desc`)
  - `search` (string, max 100, case-insensitive LIKE on `title`/`description`, wildcards escaped)
  - `type` (`INCOME|EXPENSE`)
  - `categoryId` (long)
  - `paymentMethod` (`CASH|UPI|DEBIT_CARD|CREDIT_CARD|BANK_TRANSFER|OTHER`)
  - `startDate`, `endDate` (`YYYY-MM-DD`, validates `startDate <= endDate`)
  - `minAmount`, `maxAmount` (decimal, validates `0 <= minAmount <= maxAmount`)
- **200 OK:** `PageResponse<TransactionResponse>`

#### 18. `GET /api/v1/transactions/{id}` (Auth)
- **200 OK:** `TransactionResponse`
- **Errors:** `404 RESOURCE_NOT_FOUND`.

#### 19. `POST /api/v1/transactions` (Auth)
- **Validation:** `categoryId` (required, owned by user, not archived, `category.type == type`), `type` (`INCOME|EXPENSE`), `amount` (`> 0`, max 13 integer + 2 fraction digits), `title` (1–120 chars), `description` (max 500 chars), `transactionDate` (`YYYY-MM-DD`, not > 1 year in future optional check), `paymentMethod` (valid enum).
- **Request:**
```json
{
  "categoryId": 5,
  "type": "EXPENSE",
  "amount": "450.00",
  "title": "Lunch at cafe",
  "description": "Team lunch split via UPI",
  "transactionDate": "2026-12-24",
  "paymentMethod": "UPI"
}
```
- **201 Created:**
```json
{
  "id": 101,
  "categoryId": 5,
  "categoryName": "Food & Dining",
  "categoryIcon": "utensils",
  "categoryColorHex": "#F97316",
  "type": "EXPENSE",
  "amount": "450.00",
  "title": "Lunch at cafe",
  "description": "Team lunch split via UPI",
  "transactionDate": "2026-12-24",
  "paymentMethod": "UPI",
  "createdAt": "2026-12-25T08:22:00.000Z",
  "updatedAt": "2026-12-25T08:22:00.000Z"
}
```
- **Errors:** `400 VALIDATION_ERROR`, `400 BUSINESS_RULE_VIOLATION`, `404 RESOURCE_NOT_FOUND` (foreign/missing category).

#### 20. `PUT /api/v1/transactions/{id}` (Auth)
- **Request:** Same schema as `POST`. Re-validates category ownership and type match.
- **200 OK:** Updated `TransactionResponse`.

#### 21. `DELETE /api/v1/transactions/{id}` (Auth)
- **204 No Content**
- **Errors:** `404 RESOURCE_NOT_FOUND`.

---

### 3.6 Budgets (`/api/v1/budgets`)

#### 22. `GET /api/v1/budgets` (Auth)
- **Query Params:** `year` (required, `2000..2100`, defaults to current year), `month` (required, `1..12`, defaults to current month).
- **200 OK:**
```json
{
  "year": 2026,
  "month": 12,
  "alertThresholdPct": 80,
  "totalBudgetLimit": "25000.00",
  "totalSpent": "18450.00",
  "totalRemaining": "6550.00",
  "items": [
    {
      "id": 12,
      "categoryId": 5,
      "categoryName": "Food & Dining",
      "categoryColorHex": "#F97316",
      "budgetYear": 2026,
      "budgetMonth": 12,
      "amountLimit": "6000.00",
      "spentAmount": "5100.00",
      "remainingAmount": "900.00",
      "utilizationPercent": "85.00",
      "status": "WARNING"
    }
  ]
}
```
*(Status rules: `< alertThresholdPct` = `ON_TRACK`, `>= alertThresholdPct && <= 100.00` = `WARNING`, `> 100.00` = `EXCEEDED`.)*

#### 23. `GET /api/v1/budgets/{id}` (Auth)
- **200 OK:** Single enriched budget item DTO.

#### 24. `POST /api/v1/budgets` (Auth)
- **Validation:** `categoryId` (owned, `EXPENSE`, not archived), `budgetYear` (`2000..2100`), `budgetMonth` (`1..12`), `amountLimit` (`> 0`, 2 decimals).
- **Request:** `{ "categoryId": 5, "budgetYear": 2026, "budgetMonth": 12, "amountLimit": "6000.00" }`
- **201 Created:** Enriched budget item DTO.
- **Errors:** `400 VALIDATION_ERROR`, `400 BUSINESS_RULE_VIOLATION` (`INCOME` category), `409 CONFLICT` (budget already exists for period).

#### 25. `PUT /api/v1/budgets/{id}` (Auth)
- **Request:** `{ "amountLimit": "7500.00" }`
- **200 OK:** Updated enriched budget item DTO.

#### 26. `DELETE /api/v1/budgets/{id}` (Auth)
- **204 No Content**

#### 27. `POST /api/v1/budgets/copy` (Auth, MVP+)
- **Request:** `{ "sourceYear": 2026, "sourceMonth": 11, "targetYear": 2026, "targetMonth": 12, "overwriteExisting": false }`
- **200 OK:** `{ "copiedCount": 5, "skippedCount": 1 }`

---

### 3.7 Dashboard (`/api/v1/dashboard`)

#### 28. `GET /api/v1/dashboard/summary` (Auth)
- **Query Params:** `year` (optional, default current), `month` (optional, default current), `recentLimit` (optional, default `5`, max `20`).
- **200 OK:**
```json
{
  "selectedPeriod": { "year": 2026, "month": 12 },
  "allTime": {
    "totalIncome": "185000.00",
    "totalExpense": "92450.00",
    "availableBalance": "92550.00"
  },
  "monthlySummary": {
    "income": "55000.00",
    "expense": "31200.00",
    "netSavings": "23800.00",
    "savingsRatePercent": "43.27",
    "transactionCount": 24
  },
  "categoryBreakdown": [
    { "categoryId": 7, "categoryName": "Rent & Housing", "colorHex": "#3B82F6", "amount": "15000.00", "sharePercent": "48.08" }
  ],
  "budgetAlerts": [
    { "budgetId": 12, "categoryName": "Food & Dining", "utilizationPercent": "85.00", "status": "WARNING" }
  ],
  "recentTransactions": []
}
```
*(When no data exists, totals return `"0.00"`, `savingsRatePercent` returns `null`, and arrays return `[]`.)*

---

### 3.8 Analytics (`/api/v1/analytics`)

#### 29. `GET /api/v1/analytics/income-vs-expense` (Auth)
- **Query Params:** `months` (int `1..24`, default `6`) OR explicit `startDate` & `endDate` (max span 24 months).
- **200 OK:** Zero-filled monthly array:
```json
{
  "series": [
    { "year": 2026, "month": 11, "label": "Nov 2026", "income": "55000.00", "expense": "29800.00", "net": "25200.00" },
    { "year": 2026, "month": 12, "label": "Dec 2026", "income": "55000.00", "expense": "31200.00", "net": "23800.00" }
  ]
}
```

#### 30. `GET /api/v1/analytics/category-breakdown` (Auth)
- **Query Params:** `type` (`EXPENSE|INCOME`, default `EXPENSE`), `startDate` (optional), `endDate` (optional).
- **200 OK:** `{ "type": "EXPENSE", "totalAmount": "31200.00", "categories": [ ... ] }`

#### 31. `GET /api/v1/analytics/spending-trends` (Auth)
- **Query Params:** `granularity` (`DAILY|MONTHLY`, default `DAILY`), `type` (`EXPENSE|INCOME`, default `EXPENSE`), `startDate`, `endDate` (daily capped at 93 days; monthly capped at 24 months).
- **200 OK:** `{ "granularity": "DAILY", "points": [ { "period": "2026-12-01", "amount": "450.00", "transactionCount": 2 } ] }`

#### 32. `GET /api/v1/analytics/monthly-summary` (Auth)
- **Query Params:** `year`, `month`.
- **200 OK:** `{ "year": 2026, "month": 12, "income": "...", "expense": "...", "netSavings": "...", "savingsRatePercent": "...", "averageDailyExpense": "...", "transactionCount": 24, "topExpenseCategory": { ... } }`

#### 33. `GET /api/v1/analytics/compare` (Auth)
- **Query Params:** `currentStart`, `currentEnd`, `previousStart`, `previousEnd` (all required valid `YYYY-MM-DD`).
- **200 OK:**
```json
{
  "currentPeriod": { "startDate": "2026-12-01", "endDate": "2026-12-31", "income": "55000.00", "expense": "31200.00", "net": "23800.00" },
  "previousPeriod": { "startDate": "2026-11-01", "endDate": "2026-11-30", "income": "55000.00", "expense": "29800.00", "net": "25200.00" },
  "delta": {
    "incomeAmount": "0.00",
    "incomePercent": "0.00",
    "expenseAmount": "1400.00",
    "expensePercent": "4.70",
    "netAmount": "-1400.00",
    "netPercent": "-5.56"
  }
}
```
*(When a `previousPeriod` denominator is `"0.00"`, the corresponding `*Percent` field returns `null`.)*

---

### 3.9 Reports (`/api/v1/reports`)

#### 34. `GET /api/v1/reports/transactions/export` (Auth)
- **Query Params:** Same filter params as `GET /api/v1/transactions` (excluding pagination; hard cap `10,000` rows -> `400` if exceeded, prompting narrower filter).
- **Response Headers:** `Content-Type: text/csv; charset=utf-8`, `Content-Disposition: attachment; filename="spendwise-transactions-YYYY-MM-DD.csv"`.
- **CSV Columns:** `Date,Type,Category,Title,Payment Method,Amount (INR),Description`
- **Security:** Formula-injection characters (`=`, `+`, `-`, `@`, `\t`, `\r`) prefixed with `'`.

#### 35. `GET /api/v1/reports/transactions/summary` (Auth)
- **Query Params:** Same filter params as `GET /api/v1/transactions` (excluding pagination).
- **200 OK:** `{ "filters": {...}, "recordCount": 24, "totalIncome": "55000.00", "totalExpense": "31200.00", "netCashFlow": "23800.00" }`

#### 36. `GET /api/v1/reports/monthly` (Auth)
- **Query Params:** `year`, `month`.
- **200 OK:** Full monthly financial report combining income/expense KPIs, category breakdown, payment method breakdown, and budget-vs-actual variance list.

---

### 3.10 Demo Management (`/api/v1/demo`)

#### 37. `POST /api/v1/demo/reset` (Auth — Demo Users Only, MVP+)
- **Rule:** Deletes all current user's transactions, budgets, and categories inside a single `@Transactional` call and re-seeds the canonical synthetic INR dataset.
- **200 OK:** `{ "message": "Demo data reset successfully.", "seededTransactions": 68, "seededBudgets": 6 }`
- **Errors:** `403 FORBIDDEN` (non-demo user attempting reset).
