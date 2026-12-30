# Production Readiness Assessment — SpendWise

| Attribute | Details |
| :--- | :--- |
| **System** | SpendWise — Smart Expense Management & Analytics System |
| **Phase** | Phase 8 → Phase 10/11 Readiness Baseline |
| **Last Updated** | 2026-12-30 |

---

## 1. Ready Architecture Strengths

- **Relative API URLs & Same-Origin Support:** Axios uses `VITE_API_BASE_URL || '/api'`, keeping session cookies (`HttpOnly`, `SameSite=Lax`) and SPA CSRF tokens (`XSRF-TOKEN` / `X-XSRF-TOKEN`) strictly same-origin across Vite dev proxy and Nginx/reverse-proxy production hosting.
- **Strict Production Fail-Closed Validation:** `ProductionSecurityValidator` enforces secure cookie flags (`SESSION_COOKIE_SECURE=true`), non-wildcard CORS origins, and database credentials via environment variables when the `prod` profile is active.
- **Dev Endpoint Isolation:** `/api/dev/status` exists only under `@Profile("dev & !prod")` **and** `SPENDWISE_DEV_STATUS_ENABLED=true`.
- **Graceful Shutdown & Pooling:** `server.shutdown=graceful`, `HikariCP` pool sized sensibly (`max=5, min-idle=1`), `spring.jpa.open-in-view=false`, `ddl-auto=validate`, and `spring.flyway.clean-disabled=true`.
- **Health Check:** `GET /api/v1/health` validates database connectivity without exposing credentials, JDBC URLs, or stack traces.
- **Safe Errors & Logging:** `server.error.include-stacktrace=never`, `include-message=never`, `include-binding-errors=never`, `org.hibernate.SQL=WARN`.

---

## 2. Known Single-Instance Limitations (Documented Before Scaling)

| Component | Current Implementation | Multi-Replica Production Requirement |
| :--- | :--- | :--- |
| **Session Storage & Revocation** | `HttpSession` + `SessionRegistryImpl` (JVM memory) | Migrate to Spring Session backed by Redis or JDBC |
| **Rate Limiting** | `InMemoryRateLimiter` (bounded JVM map) | Migrate to Redis / API-gateway rate limiting |
| **Demo Capacity Lock** | `ReentrantLock` in `DemoService` (single-JVM exact) | Use DB-level advisory lock or distributed counter for multi-replica deployments |
| **PDF Export / FX Conversion** | Not implemented (UTF-8 CSV + INR only) | Clearly disclosed in UI & docs; no silent relabeling |

---

## 3. Prerequisites for Phase 10 (Docker & CI/CD) and Phase 11 (Deployment)

1. **Backend Container (`backend/Dockerfile`):** Multi-stage Eclipse Temurin JDK 21 → JRE 21 image running non-root user, injecting `SPRING_PROFILES_ACTIVE=prod`, `SESSION_COOKIE_SECURE=true`, `SPENDWISE_DB_*`, and `SPENDWISE_FLYWAY_*` via runtime secrets (never baked into image layers).
2. **Frontend Container (`frontend/Dockerfile`):** Multi-stage Node 24 build → Nginx static host serving `dist/` with SPA fallback (`try_files $uri /index.html`), reverse-proxying `/api/` to backend container, and setting strict security headers.
3. **Database Service (`docker-compose.yml`):** Pin `mariadb:11.4` LTS with named persistent volume, dedicated least-privilege `spendwise_app` and `spendwise_migrator` users, and healthcheck (`healthcheck.sh`).
4. **HTTPS / Reverse Proxy:** Terminate TLS in front of Nginx/backend so `SPENDWISE_SESSION` and `XSRF-TOKEN` carry `Secure` over HTTPS.
5. **CI/CD (GitHub Actions):** Run `mvnw.cmd` / `./mvnw -B clean verify` against MariaDB `11.4` service container, plus `npm ci`, `npm test`, `npm run lint`, and `npm run build`.
6. **Observability:** Wire container healthcheck to `GET /api/v1/health`, collect structured logs with `X-Trace-Id` correlation, and monitor scheduled `DemoCleanupScheduler` removals.
7. **Database Backups:** Schedule automated `mariadb-dump` backups before enabling public traffic.
