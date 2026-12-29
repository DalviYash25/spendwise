# Database Setup Guide — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Supported Target** | **MariaDB `11.4 LTS`** (`11.4.14-MariaDB` verified locally) |
| **Windows Service** | `SpendWiseMariaDB` |
| **Host / Port** | `127.0.0.1:3307` *(localhost-only binding)* |
| **Install Directory** | `C:\Program Files\MariaDB 11.4` |
| **Databases** | `spendwise` (development), `spendwise_test` (integration tests) |
| **Legacy Note** | Existing XAMPP MariaDB `10.4.32` is EOL and must remain untouched. |
| **Last Updated** | 2026-12-29 |

---

## 1. Verify MariaDB 11.4 Installation

Run these read-only checks in PowerShell:

```powershell
# Confirm dedicated service is running
Get-Service -Name "SpendWiseMariaDB"

# Confirm client/server version
& "C:\Program Files\MariaDB 11.4\bin\mariadb.exe" --version

# Confirm localhost-only listener on port 3307
Get-NetTCPConnection -LocalPort 3307 -State Listen |
    Format-Table LocalAddress, LocalPort, State, OwningProcess
```

Expected: `SpendWiseMariaDB` is `Running`, version reports `11.4.14-MariaDB`, and `LocalAddress` is `127.0.0.1` on port `3307`.

---

## 2. Database Provisioning (Manual Owner Step)

For security, **never share or pass the MariaDB `root` password in chat, project files, logs, or command-line flags.**

1. Review [database/bootstrap.example.sql](../database/bootstrap.example.sql).
2. Generate **three unique strong passwords** (one each for `spendwise_app`, `spendwise_migrator`, and `spendwise_test_user`).
3. Open a secure interactive MariaDB prompt as `root` (MariaDB will prompt for the password without echoing it):
   ```powershell
   & "C:\Program Files\MariaDB 11.4\bin\mariadb.exe" -h 127.0.0.1 -P 3307 -u root -p
   ```
4. Execute the statements from `database/bootstrap.example.sql` inside the interactive prompt after replacing all `<REPLACE_WITH_STRONG_*>` placeholders with your generated passwords (or source a temporary copy outside the repository and delete it immediately after).
5. Confirm grants with `SHOW GRANTS FOR 'spendwise_app'@'127.0.0.1';` (and the other two users).

---

## 3. Least-Privilege User Strategy

All accounts are restricted to `'127.0.0.1'` with no `GRANT OPTION`, no `SUPER`, and no access to unrelated databases:

| User | Database | Privileges | Purpose |
| :--- | :--- | :--- | :--- |
| `spendwise_app` | `spendwise.*` | `SELECT, INSERT, UPDATE, DELETE` | Spring Boot runtime (DML only — cannot alter/drop schema) |
| `spendwise_migrator` | `spendwise.*` | `SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES` | Flyway schema migrations only |
| `spendwise_test_user` | `spendwise_test.*` | `SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES` | Isolated integration testing only (zero access to `spendwise`) |

*(Note: On Windows MariaDB without `skip-name-resolve`, connections to `127.0.0.1` resolve to `'@localhost'`. All three local provisioned accounts are verified as `spendwise_app@localhost`, `spendwise_migrator@localhost`, and `spendwise_test_user@localhost` with cross-database access denied and `CREATE`/`DROP` denied to `spendwise_app`.)*

**Never** configure `root` as `SPENDWISE_DB_USERNAME`, `SPENDWISE_FLYWAY_USERNAME`, or `SPENDWISE_TEST_DB_USERNAME`.

---

## 4. Environment Variable Configuration

Spring Boot does **not** automatically read `.env` files. SpendWise provides a process-scoped loader script (`scripts/load-env.ps1`) that sets variables only for your current PowerShell session without printing secret values or altering global Windows settings.

1. Copy the template:
   ```powershell
   Copy-Item backend\.env.example backend\.env
   ```
   *(Verify `backend/.env` stays gitignored — never commit it.)*
2. Fill in your local passwords in `backend\.env`:
   - `SPENDWISE_DB_URL` (`jdbc:mariadb://127.0.0.1:3307/spendwise?serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8`)
   - `SPENDWISE_DB_USERNAME` (`spendwise_app`) & `SPENDWISE_DB_PASSWORD`
   - `SPENDWISE_FLYWAY_URL`, `SPENDWISE_FLYWAY_USERNAME` (`spendwise_migrator`), `SPENDWISE_FLYWAY_PASSWORD`
   - `SPENDWISE_TEST_DB_URL` (`jdbc:mariadb://127.0.0.1:3307/spendwise_test?serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8`)
   - `SPENDWISE_TEST_DB_USERNAME` (`spendwise_test_user`) & `SPENDWISE_TEST_DB_PASSWORD`
3. Load Java 21 and environment variables in your terminal session:
   ```powershell
   . .\scripts\setup-java.ps1
   . .\scripts\load-env.ps1
   ```

---

## 5. Flyway Migrations & Schema Overview

Migrations live in `backend/src/main/resources/db/migration/`:

| Migration | Purpose |
| :--- | :--- |
| `V1__create_core_schema.sql` | Creates `users`, `default_category_templates`, `categories`, `transactions`, `budgets` (`InnoDB`, `utf8mb4_unicode_ci`, `DECIMAL(15,2)`, UTC `DATETIME(3)`, composite FKs, `CHECK` constraints, `ON DELETE RESTRICT`, user-prefixed indexes) |
| `V2__seed_default_category_templates.sql` | Seeds the 13 approved templates (4 `INCOME`, 9 `EXPENSE`). Kept separate from user-owned `categories`. |

**Safety settings in `application.properties`:**
- `spring.flyway.clean-disabled=true` *(never run Flyway clean against dev or prod)*
- `spring.flyway.validate-on-migrate=true`
- `spring.jpa.hibernate.ddl-auto=validate`

When starting the backend with profile `dev`, Flyway runs automatically using `spendwise_migrator`, validates checksums, and Hibernate validates every JPA entity against the live schema before serving traffic:

```powershell
. .\scripts\setup-java.ps1
. .\scripts\load-env.ps1
cd backend
.\mvnw.cmd spring-boot:run
```

*(Note: The Phase 2 dev-only smoke endpoint `/api/dev/status` stays **disabled** unless `SPENDWISE_DEV_STATUS_ENABLED=true` is also explicitly set.)*

---

## 6. Running Integration Tests Against `spendwise_test`

All database integration tests run genuinely against MariaDB `11.4` `spendwise_test` (never H2 or mocks for constraint verification):

```powershell
. .\scripts\setup-java.ps1
. .\scripts\load-env.ps1
cd backend
.\mvnw.cmd -B clean verify
```

### Test Cleanup & Isolation Strategy
- Integration tests use `@ActiveProfiles("test")`, connecting **only** to `spendwise_test`.
- Each test creates uniquely keyed synthetic fixtures (unique email addresses using UUID suffixes) and cleans up strictly in **child-first order** (`budgets` → `transactions` → `categories` → `users`) or via `@Transactional` rollback where appropriate.
- `default_category_templates` (seeded by Flyway `V2`) is never truncated or altered by tests.
- Development database (`spendwise`) is **never** touched by tests.

---

## 7. Schema Verification Queries (SQL Metadata)

**Phase 3 Verified State (2026-12-29):** Both `spendwise` and `spendwise_test` on `11.4.14-MariaDB` (`127.0.0.1:3307`) are migrated to Flyway `v2` (`success=1`), pass Hibernate `7.4.18.Final` `ddl-auto=validate`, contain all 5 core tables + `flyway_schema_history`, **13** active `default_category_templates` (4 `INCOME`, 9 `EXPENSE`), and 35 constraints across the 5 domain tables (+ PK on `flyway_schema_history`). Test tables contain 0 leftover synthetic rows after suite execution.

To manually inspect the migrated schema interactively as `spendwise_app` or `spendwise_test_user`:

```sql
SHOW TABLES;
SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;
SELECT type, COUNT(*) AS template_count FROM default_category_templates GROUP BY type;
SELECT table_name, constraint_name, constraint_type
FROM information_schema.table_constraints
WHERE table_schema = DATABASE()
ORDER BY table_name, constraint_type, constraint_name;
```

---

## 8. Troubleshooting

| Symptom | Likely Cause | Fix |
| :--- | :--- | :--- |
| `Access denied for user '...'@'localhost'` | On Windows without `skip-name-resolve`, MariaDB reverse-resolves `127.0.0.1` to `localhost`; OR angle brackets `<...>` were left around passwords in `backend/.env` | Grant the user for `'localhost'` as well (see updated `bootstrap.example.sql`), and remove any `<` `>` placeholder brackets from `backend/.env`. |
| `Access denied for user 'spendwise_app'@'127.0.0.1'` | Password mismatch or user not provisioned | Re-check `backend/.env` matches the password set via `bootstrap.example.sql`. |
| `Connection refused: 127.0.0.1:3307` | `SpendWiseMariaDB` service stopped | Start via `Start-Service SpendWiseMariaDB` (Admin PowerShell). |
| `Could not resolve placeholder 'SPENDWISE_DB_USERNAME'` | Forgot to dot-source `scripts/load-env.ps1` | Run `. .\scripts\load-env.ps1` in the same terminal before Maven. |
| `CREATE/ALTER command denied to user 'spendwise_app'` | Flyway ran with runtime user instead of migrator | Verify `SPENDWISE_FLYWAY_USERNAME=spendwise_migrator` and password are set. |
| `Schema-validation: wrong column type` | JPA `@Column` mismatch vs. Flyway DDL | Fix entity mapping to match `V1__create_core_schema.sql` (never switch to `ddl-auto=update`). |
| `XAMPP port 3306` confusion | Connecting to legacy XAMPP MariaDB `10.4` | Always verify port is `3307` (`SpendWiseMariaDB` `11.4.14`). |
