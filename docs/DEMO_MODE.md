# Demo Mode Architecture & Security — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Document Version** | 1.0.0 |
| **Phase** | Phase 6 — Isolated Per-Visitor Demo Mode (`UDD-04`) |
| **Last Updated** | 2026-12-29 |

---

## 1. Model Overview

SpendWise uses **temporary, isolated per-visitor demo accounts** — never a shared demo login.

| Endpoint | Auth | Purpose |
| :--- | :--- | :--- |
| `POST /api/v1/auth/demo` | Public (CSRF + Rate Limited) | Creates isolated demo account, seeds 6 months of synthetic INR data + 6 budgets, establishes authenticated `SPENDWISE_SESSION` |
| `POST /api/v1/demo/reset` | Auth (Demo Users Only + CSRF) | Deletes user's `budgets → transactions → categories` and re-seeds atomically |

---

## 2. Security & Resource Controls

- **Identity & Secret:** Generated email `demo-<uuid>@demo.spendwise.local`; random 256-bit `SecureRandom` secret (43 URL-safe Base64 chars, within BCrypt's 72-byte limit) hashed via `BCryptPasswordEncoder` and never returned.
- **Role & Isolation:** Strictly `role = USER`, `is_demo = true`. Visitors receive completely separate user IDs and cannot view or modify each other's data or any real account.
- **Account Restrictions:**
  - `PUT /api/v1/profile/password` returns `403 FORBIDDEN`.
  - Protected fields (`role`, `isDemo`, `email`, `id`) cannot be altered (`400 VALIDATION_ERROR`).
  - Non-demo users calling `POST /api/v1/demo/reset` receive `403 FORBIDDEN`.
- **Rate Limiting & Capacity Caps:**
  - `spendwise.demo.enabled` (`APP_DEMO_ENABLED`, default `true`; `403` when `false`).
  - `spendwise.demo.rate-limit.*`: default `5` creations / `60s` per client IP (`429 RATE_LIMIT_EXCEEDED`).
  - `spendwise.demo.max-active-accounts` (`APP_DEMO_MAX_ACTIVE`, default `25`; `429` when cap reached).
- **Transactional Atomicity:** Account creation, 13 cloned default categories, synthetic transactions, and 6 current-month budgets execute in a single `@Transactional` call. Failures roll back the entire demo account (verified by `DemoRollbackIntegrationTest`).

---

## 3. Expiration, Session Invalidation & Cleanup

- **TTL:** `spendwise.demo.ttl-minutes` (`APP_DEMO_TTL_MINUTES`, default `60`). Expiry is computed in UTC from `users.created_at + ttlMinutes` (no schema change required; uses existing index `idx_users_demo_created`).
- **Session Rejection:** `DemoExpirationFilter` runs on authenticated requests only when `principal.isDemo()` is `true` (zero DB overhead for regular accounts). Expired or cleaned-up demo sessions are immediately invalidated and receive `401 UNAUTHENTICATED`.
- **Scheduled Cleanup:** `DemoCleanupScheduler` (`@Scheduled`, interval `APP_DEMO_CLEANUP_INTERVAL_MS`, default `300000` ms) queries `findByDemoTrueAndCreatedAtBefore(cutoff)` — **never touches real accounts (`is_demo = false`)**, expires tracked sessions via `SessionRegistry`, and deletes each expired demo account inside its own `TransactionTemplate` transaction in child-first order (`budgets → transactions → categories → users`).
- **Single-Instance Limitation:** Session revocation (`SessionRegistryImpl`) and rate limiting remain in local JVM memory; multi-replica production deployments should migrate to Spring Session (Redis/JDBC) and distributed rate limiting.
