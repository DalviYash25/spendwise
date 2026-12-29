-- =============================================================================
-- SpendWise — MariaDB 11.4 LTS Bootstrap Template (PLACEHOLDERS ONLY)
-- =============================================================================
-- SECURITY RULES:
--   1. NEVER commit real passwords into this file or any tracked file.
--   2. Copy this file to a temporary local location outside Git (or edit in
--      memory), replace ALL <REPLACE_WITH_STRONG_PASSWORD_*> placeholders with
--      unique strong passwords, run interactively as root, then delete the copy.
--   3. NEVER pass root or application passwords visibly on a command line.
--   4. Do NOT modify or drop existing unrelated databases (e.g., XAMPP data).
--
-- Example interactive execution (MariaDB 11.4 on 127.0.0.1:3307):
--   "C:\Program Files\MariaDB 11.4\bin\mariadb.exe" -h 127.0.0.1 -P 3307 -u root -p
-- Then paste or source your local populated script inside the interactive prompt.
-- =============================================================================

-- 1. Create isolated development and integration-test databases
CREATE DATABASE IF NOT EXISTS `spendwise`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS `spendwise_test`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- 2. Dedicated least-privilege users (localhost-only)
-- NOTE (Windows reverse DNS): Without `skip-name-resolve` in MariaDB's my.ini,
-- MariaDB 11.4 on Windows reverse-resolves TCP connections from 127.0.0.1 to
-- 'localhost'. Granting to 'localhost' OR both '127.0.0.1' and 'localhost'
-- avoids Error 1045 (Access denied for user ...@'localhost').
--
-- 2a. Development runtime user (DML ONLY — cannot CREATE/ALTER/DROP tables)
CREATE USER IF NOT EXISTS 'spendwise_app'@'127.0.0.1'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_APP_PASSWORD>';
CREATE USER IF NOT EXISTS 'spendwise_app'@'localhost'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_APP_PASSWORD>';

-- 2b. Development schema-migration user (Flyway only — scoped to spendwise)
CREATE USER IF NOT EXISTS 'spendwise_migrator'@'127.0.0.1'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_MIGRATOR_PASSWORD>';
CREATE USER IF NOT EXISTS 'spendwise_migrator'@'localhost'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_MIGRATOR_PASSWORD>';

-- 2c. Integration-test user (DDL + DML scoped ONLY to spendwise_test)
CREATE USER IF NOT EXISTS 'spendwise_test_user'@'127.0.0.1'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_TEST_PASSWORD>';
CREATE USER IF NOT EXISTS 'spendwise_test_user'@'localhost'
    IDENTIFIED BY '<REPLACE_WITH_STRONG_TEST_PASSWORD>';

-- 3. Grant least-required privileges (no GRANT OPTION, no root, no cross-DB access)
GRANT SELECT, INSERT, UPDATE, DELETE
    ON `spendwise`.* TO 'spendwise_app'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE
    ON `spendwise`.* TO 'spendwise_app'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON `spendwise`.* TO 'spendwise_migrator'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON `spendwise`.* TO 'spendwise_migrator'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON `spendwise_test`.* TO 'spendwise_test_user'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON `spendwise_test`.* TO 'spendwise_test_user'@'localhost';

-- 4. Verify grants (optional sanity check)
SHOW GRANTS FOR 'spendwise_app'@'localhost';
SHOW GRANTS FOR 'spendwise_migrator'@'localhost';
SHOW GRANTS FOR 'spendwise_test_user'@'localhost';
