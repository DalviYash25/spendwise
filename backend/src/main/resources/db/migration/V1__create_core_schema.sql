-- =============================================================================
-- SpendWise — V1 Core Relational Schema (MariaDB 11.4 LTS, InnoDB, utf8mb4)
-- =============================================================================
-- Design highlights:
--   - All monetary amounts use DECIMAL(15, 2) with CHECK (> 0)
--   - All timestamps use DATETIME(3) in UTC
--   - Composite unique key categories(id, user_id, type) enables composite FKs
--     on transactions and budgets to enforce same-user ownership AND type match
--     directly at the database level
--   - Deletion uses explicit ON DELETE RESTRICT (child-first deletion strategy)
--     to avoid conflicting multi-path InnoDB cascade traps and accidental loss
-- =============================================================================

CREATE TABLE users (
    id                         BIGINT            NOT NULL AUTO_INCREMENT,
    full_name                  VARCHAR(100)      NOT NULL,
    email                      VARCHAR(150)      NOT NULL,
    password_hash              VARCHAR(255)      NOT NULL,
    role                       VARCHAR(20)       NOT NULL DEFAULT 'USER',
    preferred_currency         CHAR(3)           NOT NULL DEFAULT 'INR',
    theme_preference           VARCHAR(16)       NOT NULL DEFAULT 'SYSTEM',
    budget_alert_threshold_pct TINYINT UNSIGNED  NOT NULL DEFAULT 80,
    is_demo                    TINYINT(1)        NOT NULL DEFAULT 0,
    is_active                  TINYINT(1)        NOT NULL DEFAULT 1,
    created_at                 DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at                 DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('USER')),
    CONSTRAINT chk_users_currency CHECK (preferred_currency IN ('INR', 'USD', 'EUR', 'GBP')),
    CONSTRAINT chk_users_theme CHECK (theme_preference IN ('LIGHT', 'DARK', 'SYSTEM')),
    CONSTRAINT chk_users_alert_pct CHECK (budget_alert_threshold_pct BETWEEN 1 AND 100),
    CONSTRAINT chk_users_is_demo CHECK (is_demo IN (0, 1)),
    CONSTRAINT chk_users_is_active CHECK (is_active IN (0, 1)),
    INDEX idx_users_demo_created (is_demo, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE default_category_templates (
    id          BIGINT            NOT NULL AUTO_INCREMENT,
    name        VARCHAR(60)       NOT NULL,
    type        VARCHAR(16)       NOT NULL,
    icon        VARCHAR(40)       NOT NULL DEFAULT 'tag',
    color_hex   CHAR(7)           NOT NULL DEFAULT '#64748B',
    sort_order  SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    is_active   TINYINT(1)        NOT NULL DEFAULT 1,
    created_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_default_category_templates PRIMARY KEY (id),
    CONSTRAINT uq_default_cat_type_name UNIQUE (type, name),
    CONSTRAINT chk_default_cat_type CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT chk_default_cat_color CHECK (color_hex REGEXP '^#[0-9A-Fa-f]{6}$'),
    CONSTRAINT chk_default_cat_is_active CHECK (is_active IN (0, 1)),
    INDEX idx_default_cat_active_sort (is_active, type, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    name        VARCHAR(60)  NOT NULL,
    type        VARCHAR(16)  NOT NULL,
    icon        VARCHAR(40)  NOT NULL DEFAULT 'tag',
    color_hex   CHAR(7)      NOT NULL DEFAULT '#64748B',
    is_default  TINYINT(1)   NOT NULL DEFAULT 0,
    is_archived TINYINT(1)   NOT NULL DEFAULT 0,
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT uq_categories_user_type_name UNIQUE (user_id, type, name),
    CONSTRAINT uq_categories_id_user_type UNIQUE (id, user_id, type),
    CONSTRAINT fk_categories_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_categories_type CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT chk_categories_color CHECK (color_hex REGEXP '^#[0-9A-Fa-f]{6}$'),
    CONSTRAINT chk_categories_is_default CHECK (is_default IN (0, 1)),
    CONSTRAINT chk_categories_is_archived CHECK (is_archived IN (0, 1)),
    INDEX idx_categories_user_archived_type (user_id, is_archived, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE transactions (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    user_id          BIGINT         NOT NULL,
    category_id      BIGINT         NOT NULL,
    type             VARCHAR(16)    NOT NULL,
    amount           DECIMAL(15, 2) NOT NULL,
    title            VARCHAR(120)   NOT NULL,
    description      VARCHAR(500)   NULL DEFAULT NULL,
    transaction_date DATE           NOT NULL,
    payment_method   VARCHAR(24)    NOT NULL DEFAULT 'UPI',
    created_at       DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at       DATETIME(3)    NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_transactions PRIMARY KEY (id),
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_category_owner_type
        FOREIGN KEY (category_id, user_id, type)
        REFERENCES categories (id, user_id, type)
        ON DELETE RESTRICT,
    CONSTRAINT chk_transactions_type CHECK (type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_transactions_payment_method
        CHECK (payment_method IN ('CASH', 'UPI', 'DEBIT_CARD', 'CREDIT_CARD', 'BANK_TRANSFER', 'OTHER')),
    INDEX idx_txn_user_date_id (user_id, transaction_date DESC, id DESC),
    INDEX idx_txn_user_type_date_amount (user_id, type, transaction_date, amount),
    INDEX idx_txn_user_cat_date (user_id, category_id, transaction_date),
    INDEX idx_txn_user_method_date (user_id, payment_method, transaction_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE budgets (
    id            BIGINT            NOT NULL AUTO_INCREMENT,
    user_id       BIGINT            NOT NULL,
    category_id   BIGINT            NOT NULL,
    category_type VARCHAR(16)       NOT NULL DEFAULT 'EXPENSE',
    budget_year   SMALLINT UNSIGNED NOT NULL,
    budget_month  TINYINT UNSIGNED  NOT NULL,
    amount_limit  DECIMAL(15, 2)    NOT NULL,
    created_at    DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_budgets PRIMARY KEY (id),
    CONSTRAINT uq_budgets_user_cat_period UNIQUE (user_id, category_id, budget_year, budget_month),
    CONSTRAINT fk_budgets_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_budgets_category_owner_expense
        FOREIGN KEY (category_id, user_id, category_type)
        REFERENCES categories (id, user_id, type)
        ON DELETE RESTRICT,
    CONSTRAINT chk_budgets_category_type_expense CHECK (category_type = 'EXPENSE'),
    CONSTRAINT chk_budgets_year CHECK (budget_year BETWEEN 2000 AND 2100),
    CONSTRAINT chk_budgets_month CHECK (budget_month BETWEEN 1 AND 12),
    CONSTRAINT chk_budgets_amount_positive CHECK (amount_limit > 0),
    INDEX idx_budgets_user_period (user_id, budget_year, budget_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
