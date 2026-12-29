# Transaction & Category Management APIs — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Document Version** | 1.0.0 |
| **Phase** | Phase 5 — Transaction and Category Management APIs |
| **Base Path** | `/api/v1` |
| **Authentication** | Required on all 11 endpoints (`SPENDWISE_SESSION` cookie + `X-XSRF-TOKEN` on mutating requests) |
| **Last Updated** | 2026-12-29 |

---

## 1. Implemented Endpoints (11 Total in Phase 5)

### Categories (`/api/v1/categories`)
| Method | Path | Purpose | Success |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/categories?type=INCOME\|EXPENSE&includeArchived=false` | List authenticated user's categories (`type ASC, name ASC`) | `200 OK` |
| `GET` | `/api/v1/categories/{id}` | Get single owned category | `200 OK` |
| `POST` | `/api/v1/categories` | Create custom category | `201 Created` (+ `Location`) |
| `PUT` | `/api/v1/categories/{id}` | Update `name`, `icon`, `colorHex` (`type` immutable) | `200 OK` |
| `PATCH` | `/api/v1/categories/{id}/archive` | Archive or unarchive category | `200 OK` |
| `DELETE` | `/api/v1/categories/{id}` | Delete unused custom category | `204 No Content` |

### Transactions (`/api/v1/transactions`)
| Method | Path | Purpose | Success |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/transactions` | Paginated, sorted, filtered, searchable ledger | `200 OK` |
| `GET` | `/api/v1/transactions/{id}` | Get single owned transaction | `200 OK` |
| `POST` | `/api/v1/transactions` | Create income or expense transaction | `201 Created` (+ `Location`) |
| `PUT` | `/api/v1/transactions/{id}` | Update owned transaction | `200 OK` |
| `DELETE` | `/api/v1/transactions/{id}` | Delete owned transaction | `204 No Content` |

---

## 2. Category Request & Response Examples

### Create (`POST /api/v1/categories`)
```json
{
  "name": "Subscriptions",
  "type": "EXPENSE",
  "icon": "repeat",
  "colorHex": "#6366F1"
}
```
### Response (`201 Created`)
```json
{
  "id": 14,
  "name": "Subscriptions",
  "type": "EXPENSE",
  "icon": "repeat",
  "colorHex": "#6366F1",
  "isDefault": false,
  "isArchived": false,
  "createdAt": "2026-12-29T12:50:00.000Z",
  "updatedAt": "2026-12-29T12:50:00.000Z"
}
```

### Category Business Rules
- Every category belongs strictly to the authenticated user (`SecurityContext` principal ID).
- Name normalization trims whitespace and collapses repeated internal spaces; `icon` is trimmed/lowercased (`^[a-z0-9-]+$`); `colorHex` is uppercased (`^#[0-9A-Fa-f]{6}$`).
- Duplicate `(user_id, type, name)` (case-insensitive) returns `409 CONFLICT` (also handles concurrent inserts via `uq_categories_user_type_name`).
- `type` is immutable once created (`UpdateCategoryRequest` excludes `type`; passing `type` in `PUT` JSON returns `400 VALIDATION_ERROR` due to strict deserialization).
- **Default category protection:** Cloned default categories (`isDefault: true`) can be updated (`name`, `icon`, `colorHex`) and archived/unarchived, but **cannot be hard-deleted** (`409 CONFLICT`: archive instead).
- **Reference protection:** Custom categories referenced by existing transactions or budgets **cannot be deleted** (`409 CONFLICT`). Concurrent delete-vs-insert races are caught by MariaDB `ON DELETE RESTRICT` and mapped to `409 CONFLICT`.

---

## 3. Transaction Request & Response Examples

### Create / Update (`POST /api/v1/transactions`, `PUT /api/v1/transactions/{id}`)
```json
{
  "categoryId": 5,
  "type": "EXPENSE",
  "amount": "1250.50",
  "title": "Team lunch",
  "description": "Split via UPI",
  "transactionDate": "2026-12-24",
  "paymentMethod": "UPI"
}
```
### Response (`201 Created` / `200 OK`)
```json
{
  "id": 101,
  "categoryId": 5,
  "categoryName": "Food & Dining",
  "categoryIcon": "utensils",
  "categoryColorHex": "#F97316",
  "type": "EXPENSE",
  "amount": "1250.50",
  "title": "Team lunch",
  "description": "Split via UPI",
  "transactionDate": "2026-12-24",
  "paymentMethod": "UPI",
  "createdAt": "2026-12-29T12:50:10.000Z",
  "updatedAt": "2026-12-29T12:50:10.000Z"
}
```

### Transaction Business Rules
- `categoryId` must exist and belong to the authenticated user (`404 RESOURCE_NOT_FOUND` otherwise, preventing enumeration).
- New transactions cannot use an archived category (`400 BUSINESS_RULE_VIOLATION`). On `PUT`, editing a transaction that already references an archived category is allowed, while moving a transaction *into* a different archived category is blocked (`400 BUSINESS_RULE_VIOLATION`).
- `type` must match `category.type` (`400 BUSINESS_RULE_VIOLATION`; also enforced in MariaDB via composite FK `fk_transactions_category_owner_type`).
- `transactionDate` must be valid ISO `YYYY-MM-DD` within `2000-01-01`..`2100-12-31`.
- Blank `description` strings are normalized to `null`.

---

## 4. Exact Monetary Handling (`UDD-02`)
- Persisted as MariaDB `DECIMAL(15,2)`, represented in Java as `BigDecimal`, and exchanged in JSON as **fixed two-decimal strings** (e.g., `"1250.50"`).
- `StrictMoneyDeserializer` rejects raw JSON numbers (e.g., `450.50`), zero (`"0"`, `"0.00"`), negative values, signed values (`"+10.00"`), commas, scientific notation (`"1e3"`), leading zeros (`"01.50"`), > 13 integer digits (`"10000000000000.00"`), and > 2 decimal places (`"10.123"`, `"10.000"`). Never truncates silently.
- Accepted range: `"0.01"` to `"9999999999999.99"`. Inputs like `"1250"` or `"1250.5"` are scaled cleanly with `RoundingMode.UNNECESSARY` and returned as `"1250.00"` / `"1250.50"`.

---

## 5. Filtering, Search, Sorting & Pagination (`GET /api/v1/transactions`)

| Query Param | Default | Rules |
| :--- | :--- | :--- |
| `page` | `0` | Integer `>= 0` |
| `size` | `20` | Integer `1..100` |
| `sort` | `transactionDate,desc` | Allowlist: `transactionDate`, `amount`, `createdAt`, `title`; direction `asc` or `desc`. Always appends deterministic secondary sort key `id` with matching direction. |
| `search` | — | Max `100` chars; case-insensitive LIKE on `title` and `description` with `\`, `%`, `_` escaped (`ESCAPE '\'`). |
| `type` | — | `INCOME` or `EXPENSE` |
| `categoryId` | — | Scoped alongside `user_id` predicate |
| `paymentMethod` | — | `CASH`, `UPI`, `DEBIT_CARD`, `CREDIT_CARD`, `BANK_TRANSFER`, `OTHER` |
| `startDate` / `endDate` | — | Inclusive `YYYY-MM-DD`; validates `startDate <= endDate` |
| `minAmount` / `maxAmount` | — | Strict unsigned decimal string (`0.00..9999999999999.99`); validates `minAmount <= maxAmount` |

Queries use parameterized JPA `Specification` (`TransactionSpecification`) with `@EntityGraph(attributePaths = "category")` on `TransactionRepository.findAll(...)` and `findByIdAndUserId(...)` to fetch category metadata in a single joined query without N+1 queries.

---

## 6. Authorization & Error Responses
- All endpoints derive user ID strictly from `@AuthenticationPrincipal CustomUserDetails`.
- Unknown or protected JSON fields (`userId`, `id`, `isDefault`, etc.) return `400 VALIDATION_ERROR`.
- Accessing another user's category or transaction ID returns `404 RESOURCE_NOT_FOUND` (identical to nonexistent IDs).
- Filtering with another user's `categoryId` returns an empty page (`totalElements: 0`).
- Error payloads follow `ApiError` (`timestamp`, `status`, `error`, `code`, `message`, `path`, `traceId`, optional `fieldErrors`) with zero stack traces, SQL errors, or internal class names.

---

## 7. Verified Test Results & Limitations (2026-12-29)
- **Backend (`mvnw.cmd -B clean verify`):** **81/81 tests passed** (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` + MariaDB `11.4.14` (`spendwise_test`):
  - `CategoryAndTransactionApiIntegrationTest`: `5/5` (covering all 47 required scenarios)
  - `MoneyUtilsTest`: `24/24` (BVA & formatting)
  - Phase 2–4 regressions: `52/52` (`AuthAndSecurityIntegrationTest` `11/11`, `RegistrationRollbackIntegrationTest` `1/1`, `StrongPasswordValidatorTest` `13/13`, `InMemoryRateLimiterTest` `5/5`, `ProductionSecurityValidatorTest` `5/5`, `MariaDbPersistenceIntegrationTest` `11/11`, `DevStatusController*` `5/5`, `SpendwiseBackendApplicationTests` `1/1`)
- **Live E2E (`127.0.0.1:8080`, `dev` profile, `spendwise` DB):** Verified two-account (`Account A` / `Account B`) lifecycle, cross-user `404` rejections across all operations, `409` delete protection, `EXPLAIN` index plan (`idx_txn_user_date_id` + `PRIMARY eq_ref`), and targeted cleanup (`0` rows left in `users`, `categories`, `transactions`).
- **Frontend:** `npm run lint` (`0` errors, `0` warnings) and `npm run build` (`vite v8.4.6`, passed).
- **Known Limitations:**
  - Substring keyword search (`LIKE '%term%'`) cannot use standard B-Tree indexes; adequate for personal ledgers (1k–25k rows/user) scoped by `user_id` and date range. Consider `FULLTEXT` indexing only if measured scale requires it.
  - `TransactionRepository.java` uses Spring's deprecated `@NonNull`/`@Nullable` annotations (compiles cleanly; can migrate to JSpecify `@NonNull`/`@Nullable` in a minor cleanup).
  - No budget, dashboard, analytics, report, or full UI screens are implemented yet (scheduled for Phases 6–8).
