# Database Design — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Database Engine** | **MariaDB `11.4 LTS`** (`11.4.14-MariaDB` verified on `127.0.0.1:3307`, service `SpendWiseMariaDB`) — *XAMPP MariaDB `10.4.32` is EOL and untouched* |
| **Storage Engine** | `InnoDB` (ACID transactions, row-level locking, FK enforcement) |
| **Character Set / Collation** | `utf8mb4` / `utf8mb4_unicode_ci` |
| **Schema & Test Isolation** | Separate `spendwise` (dev) and `spendwise_test` (test) databases with dedicated least-privilege users (`spendwise_app`, `spendwise_migrator`, `spendwise_test_user`). |
| **Migrations** | Flyway `12.4.0` (`flyway-mysql`) — `V1__create_core_schema.sql`, `V2__seed_default_category_templates.sql`, `clean-disabled=true` |
| **Hibernate DDL Mode** | `validate` (never `update` or `create-drop` outside isolated scratch tests) |
| **Timestamps** | `DATETIME(3)` stored in **UTC** (mapped to Java `java.time.Instant`) |
| **Monetary Precision** | `DECIMAL(15, 2)` (max `9,999,999,999,999.99`, mapped to Java `BigDecimal`) |
| **Document Version** | 1.1.0 |
| **Verification Status** | Phase 3 Verified — Flyway `V1`/`V2` + Hibernate `validate` passed on `spendwise` and `spendwise_test` |
| **Last Updated** | 2026-12-29 |

---

## 1. Entity Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ CATEGORIES : "owns"
    USERS ||--o{ TRANSACTIONS : "owns"
    USERS ||--o{ BUDGETS : "owns"
    CATEGORIES ||--o{ TRANSACTIONS : "classifies (id, user_id, type)"
    CATEGORIES ||--o{ BUDGETS : "caps EXPENSE (id, user_id, category_type)"
    DEFAULT_CATEGORY_TEMPLATES {
        BIGINT id PK
        VARCHAR_60 name
        VARCHAR_16 type
        VARCHAR_40 icon
        CHAR_7 color_hex
        SMALLINT sort_order
        TINYINT_1 is_active
        DATETIME_3 created_at
        DATETIME_3 updated_at
    }
    USERS {
        BIGINT id PK
        VARCHAR_100 full_name
        VARCHAR_150 email UK
        VARCHAR_255 password_hash
        VARCHAR_20 role
        CHAR_3 preferred_currency
        VARCHAR_16 theme_preference
        TINYINT budget_alert_threshold_pct
        TINYINT_1 is_demo
        TINYINT_1 is_active
        DATETIME_3 created_at
        DATETIME_3 updated_at
    }
    CATEGORIES {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR_60 name
        VARCHAR_16 type
        VARCHAR_40 icon
        CHAR_7 color_hex
        TINYINT_1 is_default
        TINYINT_1 is_archived
        DATETIME_3 created_at
        DATETIME_3 updated_at
    }
    TRANSACTIONS {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT category_id FK
        VARCHAR_16 type
        DECIMAL_15_2 amount
        VARCHAR_120 title
        VARCHAR_500 description
        DATE transaction_date
        VARCHAR_24 payment_method
        DATETIME_3 created_at
        DATETIME_3 updated_at
    }
    BUDGETS {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT category_id FK
        VARCHAR_16 category_type
        SMALLINT budget_year
        TINYINT budget_month
        DECIMAL_15_2 amount_limit
        DATETIME_3 created_at
        DATETIME_3 updated_at
    }
```

---

## 2. Key Normalization & Integrity Decisions

1. **Third Normal Form (3NF):**
   - No duplicated category names/icons/colors inside `transactions` or `budgets`.
   - No stored derived columns (such as `spent_amount`, `remaining_amount`, or `available_balance`) that could drift out of sync with actual transactions. Aggregations are computed dynamically via indexed SQL queries.
2. **User-Owned Default Categories (No `NULL user_id`):**
   - On registration, active rows from `default_category_templates` are cloned into `categories` with `user_id = <new user id>` and `is_default = 1`.
   - **Why?** In MariaDB, `UNIQUE (user_id, type, name)` allows multiple `NULL` values, and InnoDB forbids generated columns referencing FK columns with `ON DELETE CASCADE`. Cloning default categories avoids both traps, supports per-user customization/archiving, and makes every query strictly `WHERE user_id = ?`.
3. **Database-Enforced Ownership & Type Consistency (Composite FKs):**
   - `categories` declares `UNIQUE KEY uq_categories_id_user_type (id, user_id, type)`.
   - `transactions` references `(category_id, user_id, type)` -> guarantees a user **cannot** use another user's category AND **cannot** store an `INCOME` transaction under an `EXPENSE` category.
   - `budgets` stores `category_type VARCHAR(16) NOT NULL DEFAULT 'EXPENSE'` with `CHECK (category_type = 'EXPENSE')` and references `(category_id, user_id, category_type)` -> guarantees budgets **only** apply to the user's own `EXPENSE` categories.
4. **No Floating-Point Money:**
   - All amounts use `DECIMAL(15, 2)` with `CHECK (amount > 0)` / `CHECK (amount_limit > 0)`.
5. **MariaDB 11.4 LTS Target & Legacy Note:**
   - All `CHECK` constraints are natively enforced in **MariaDB 11.4 LTS** (our supported target from Phase 3 onward).
   - Existing local XAMPP MariaDB `10.4.32` is **end-of-life (EOL)** upstream and must not be treated as a supported production or long-term development target.
   - Using `VARCHAR` + `CHECK` instead of `ENUM` simplifies future migrations and Hibernate 7 mappings.

---

## 3. Table Definitions

### 3.1 `users`
Stores authenticated user accounts, security credentials, and UI/budget preferences.

| Column | Data Type | Constraints | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` | — | Surrogate primary key |
| `full_name` | `VARCHAR(100)` | `NOT NULL` | — | Display name |
| `email` | `VARCHAR(150)` | `NOT NULL`, `UNIQUE (uq_users_email)` | — | Lowercased login email |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | — | BCrypt hash (never returned in API) |
| `role` | `VARCHAR(20)` | `NOT NULL`, `CHECK (role IN ('USER'))` | `'USER'` | Authorization role (extensible later) |
| `preferred_currency` | `CHAR(3)` | `NOT NULL`, `CHECK (preferred_currency IN ('INR','USD','EUR','GBP'))` | `'INR'` | Display currency ISO 4217 code |
| `theme_preference` | `VARCHAR(16)` | `NOT NULL`, `CHECK (theme_preference IN ('LIGHT','DARK','SYSTEM'))` | `'SYSTEM'` | UI theme preference |
| `budget_alert_threshold_pct` | `TINYINT UNSIGNED` | `NOT NULL`, `CHECK (budget_alert_threshold_pct BETWEEN 1 AND 100)` | `80` | Warning threshold percentage |
| `is_demo` | `TINYINT(1)` | `NOT NULL`, `CHECK (is_demo IN (0, 1))` | `0` | Flags synthetic demo accounts |
| `is_active` | `TINYINT(1)` | `NOT NULL`, `CHECK (is_active IN (0, 1))` | `1` | Soft disable flag |
| `created_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3)` | UTC creation timestamp |
| `updated_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | UTC last update timestamp |

*Note on case-insensitive email uniqueness:* Under `utf8mb4_unicode_ci`, uniqueness is case-insensitive automatically; application layer also normalizes `email.trim().toLowerCase(Locale.ROOT)`.

---

### 3.2 `default_category_templates`
Read-only reference catalog copied into `categories` when a new user registers.

| Column | Data Type | Constraints | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` | — | Surrogate primary key |
| `name` | `VARCHAR(60)` | `NOT NULL` | — | Canonical category name |
| `type` | `VARCHAR(16)` | `NOT NULL`, `CHECK (type IN ('INCOME','EXPENSE'))` | — | Category direction |
| `icon` | `VARCHAR(40)` | `NOT NULL` | `'tag'` | Frontend icon identifier |
| `color_hex` | `CHAR(7)` | `NOT NULL` | `'#64748B'` | Hex color (`#RRGGBB`, validated in app) |
| `sort_order` | `SMALLINT UNSIGNED` | `NOT NULL` | `0` | Default UI display ordering |
| `is_active` | `TINYINT(1)` | `NOT NULL`, `CHECK (is_active IN (0, 1))` | `1` | Whether copied to new signups |
| `created_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3)` | UTC creation timestamp |
| `updated_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | UTC last update timestamp |

**Constraints:** `UNIQUE KEY uq_default_cat_type_name (type, name)`

**Seeded Templates (`V2__seed_default_category_templates.sql`):**
- **INCOME (4):** `Salary`, `Freelance`, `Investment`, `Other Income`
- **EXPENSE (9):** `Food & Dining`, `Groceries`, `Rent & Housing`, `Transport`, `Utilities`, `Healthcare`, `Shopping`, `Entertainment`, `Education`

---

### 3.3 `categories`
User-owned income and expense categories (both cloned defaults and custom categories).

| Column | Data Type | Constraints | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` | — | Surrogate primary key |
| `user_id` | `BIGINT` | `NOT NULL`, `FK -> users(id) ON DELETE RESTRICT` | — | Owner user ID |
| `name` | `VARCHAR(60)` | `NOT NULL` | — | Category display name |
| `type` | `VARCHAR(16)` | `NOT NULL`, `CHECK (type IN ('INCOME','EXPENSE'))` | — | Immutable category type |
| `icon` | `VARCHAR(40)` | `NOT NULL` | `'tag'` | Frontend icon identifier |
| `color_hex` | `CHAR(7)` | `NOT NULL` | `'#64748B'` | Hex color (`#RRGGBB`) |
| `is_default` | `TINYINT(1)` | `NOT NULL`, `CHECK (is_default IN (0, 1))` | `0` | `1` if cloned from template |
| `is_archived` | `TINYINT(1)` | `NOT NULL`, `CHECK (is_archived IN (0, 1))` | `0` | Hidden from new txn selectors |
| `created_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3)` | UTC creation timestamp |
| `updated_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | UTC last update timestamp |

**Constraints:**
- `CONSTRAINT fk_categories_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT`
- `UNIQUE KEY uq_categories_user_type_name (user_id, type, name)`
- `UNIQUE KEY uq_categories_id_user_type (id, user_id, type)` *(target for composite FKs in `transactions` and `budgets`)*

---

### 3.4 `transactions`
Individual income and expense ledger entries strictly owned by a single user.

| Column | Data Type | Constraints | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` | — | Surrogate primary key |
| `user_id` | `BIGINT` | `NOT NULL`, `FK -> users(id) ON DELETE RESTRICT` | — | Owner user ID |
| `category_id` | `BIGINT` | `NOT NULL` | — | Linked category ID |
| `type` | `VARCHAR(16)` | `NOT NULL`, `CHECK (type IN ('INCOME','EXPENSE'))` | — | Must match `categories.type` |
| `amount` | `DECIMAL(15, 2)` | `NOT NULL`, `CHECK (amount > 0)` | — | Strictly positive INR amount |
| `title` | `VARCHAR(120)` | `NOT NULL` | — | Concise transaction title |
| `description` | `VARCHAR(500)` | `NULL` | `NULL` | Optional notes |
| `transaction_date` | `DATE` | `NOT NULL` | — | Accounting date (local date) |
| `payment_method` | `VARCHAR(24)` | `NOT NULL`, `CHECK (payment_method IN ('CASH','UPI','DEBIT_CARD','CREDIT_CARD','BANK_TRANSFER','OTHER'))` | `'UPI'` | Payment channel |
| `created_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3)` | UTC creation timestamp |
| `updated_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | UTC last update timestamp |

**Constraints:**
- `CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT`
- `CONSTRAINT fk_transactions_category_owner_type FOREIGN KEY (category_id, user_id, type) REFERENCES categories(id, user_id, type) ON DELETE RESTRICT`

*(Schema refinement implemented in Phase 3: ALL foreign keys use **`ON DELETE RESTRICT`** instead of mixing `CASCADE` on `users` with `RESTRICT` on `categories`. This eliminates ambiguous multi-path InnoDB cascade conflicts and prevents accidental mass deletion of financial ledgers. User/demo deletion executes explicitly in **child-first order** inside a transaction: `budgets` → `transactions` → `categories` → `users`.)*

---

### 3.5 `budgets`
Monthly spending caps for a user's `EXPENSE` categories.

| Column | Data Type | Constraints | Default | Description |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` | — | Surrogate primary key |
| `user_id` | `BIGINT` | `NOT NULL`, `FK -> users(id) ON DELETE RESTRICT` | — | Owner user ID |
| `category_id` | `BIGINT` | `NOT NULL` | — | Expense category ID |
| `category_type` | `VARCHAR(16)` | `NOT NULL`, `CHECK (category_type = 'EXPENSE')` | `'EXPENSE'` | Enforces expense-only budget |
| `budget_year` | `SMALLINT UNSIGNED` | `NOT NULL`, `CHECK (budget_year BETWEEN 2000 AND 2100)` | — | Calendar year |
| `budget_month` | `TINYINT UNSIGNED` | `NOT NULL`, `CHECK (budget_month BETWEEN 1 AND 12)` | — | Calendar month (`1–12`) |
| `amount_limit` | `DECIMAL(15, 2)` | `NOT NULL`, `CHECK (amount_limit > 0)` | — | Monthly limit in INR |
| `created_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3)` | UTC creation timestamp |
| `updated_at` | `DATETIME(3)` | `NOT NULL` | `CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)` | UTC last update timestamp |

**Constraints:**
- `CONSTRAINT fk_budgets_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT`
- `CONSTRAINT fk_budgets_category_owner_expense FOREIGN KEY (category_id, user_id, category_type) REFERENCES categories(id, user_id, type) ON DELETE RESTRICT`
- `UNIQUE KEY uq_budgets_user_cat_period (user_id, category_id, budget_year, budget_month)`

---

## 4. Relationships Summary

| Parent Table | Child Table | Cardinality | Delete Rule | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `users` | `categories` | `1 : N` | `RESTRICT` | Every category belongs to one user; child-first deletion |
| `users` | `transactions` | `1 : N` | `RESTRICT` | Every transaction belongs to one user; child-first deletion |
| `users` | `budgets` | `1 : N` | `RESTRICT` | Every budget belongs to one user; child-first deletion |
| `categories` | `transactions` | `1 : N` | `RESTRICT` | Prevents orphan transactions; guides users to archive instead |
| `categories` | `budgets` | `1 : N` | `RESTRICT` | Prevents orphan budgets; only `EXPENSE` categories allowed |

---

## 5. Indexing Strategy

Indexes are ordered strictly with `user_id` as the leading column (leftmost prefix rule) because every application query is scoped to a single authenticated user.

| Table | Index Name | Columns | Primary Query Pattern Supported |
| :--- | :--- | :--- | :--- |
| `default_category_templates` | `idx_default_cat_active_sort` | `(is_active, type, sort_order)` | Active template lookup for Phase 4 signup cloning |
| `users` | `uq_users_email` (UNIQUE) | `(email)` | Login & duplicate registration check |
| `users` | `idx_users_demo_created` | `(is_demo, created_at)` | Scheduled cleanup of expired demo accounts |
| `categories` | `uq_categories_user_type_name` (UNIQUE) | `(user_id, type, name)` | User category list & duplicate name check |
| `categories` | `uq_categories_id_user_type` (UNIQUE) | `(id, user_id, type)` | Composite FK target & ownership lookup |
| `categories` | `idx_categories_user_archived_type` | `(user_id, is_archived, type)` | Active dropdown filtering on transaction forms |
| `transactions` | `idx_txn_user_date_id` | `(user_id, transaction_date DESC, id DESC)` | Default paginated ledger, recent transactions, date-range filters |
| `transactions` | `idx_txn_user_type_date_amount` | `(user_id, type, transaction_date, amount)` | Covering index for dashboard KPIs, income-vs-expense, trend aggregates |
| `transactions` | `idx_txn_user_cat_date` | `(user_id, category_id, transaction_date)` | Category filters, budget spent calculation, category breakdown charts |
| `transactions` | `idx_txn_user_method_date` | `(user_id, payment_method, transaction_date)` | Payment method filtering |
| `budgets` | `uq_budgets_user_cat_period` (UNIQUE) | `(user_id, category_id, budget_year, budget_month)` | Uniqueness + period lookup per category |
| `budgets` | `idx_budgets_user_period` | `(user_id, budget_year, budget_month)` | Listing all budgets for a given month |

### Indexing Trade-offs
- Keyword search (`LIKE '%term%'`) on `title` and `description` cannot use standard B-Tree indexes. For typical personal expense volumes (1k–25k rows per user) filtered first by `user_id` and `transaction_date`, a bounded scan completes in a few milliseconds on MariaDB. If scale ever requires full-text search, a `FULLTEXT` index can be evaluated in a future phase.
- Covering index `idx_txn_user_type_date_amount` trades minimal write overhead for fast dashboard and analytics aggregation without extra table lookups.

---

## 6. Future Tables (Out of Scope for MVP)
- `SPRING_SESSION` / `SPRING_SESSION_ATTRIBUTES` — Only needed when migrating from single-node in-memory sessions to horizontally scaled instances.
- `recurring_transactions` — Future Phase (`FE-002`).
- `receipt_attachments` — Future Phase (`FE-003`).
- `audit_logs` — Optional security audit trail for account/password events in future hardening.
