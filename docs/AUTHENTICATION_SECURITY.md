# Authentication & Security Architecture — SpendWise

| Attribute | Details |
| :--- | :--- |
| **Document Version** | 1.0.0 |
| **Phase** | Phase 4 — Authentication, Authorization and Security |
| **Security Stack** | Spring Boot `4.1.4` · Spring Security `7.1.4` · Java `21` · MariaDB `11.4.14` |
| **Last Updated** | 2026-12-29 |

---

## 1. Security Model Overview

SpendWise uses **server-side stateful HTTP sessions** paired with **Spring Security 7 SPA CSRF protection**, **adaptive BCrypt password hashing**, **default-deny authorization**, and **same-origin Vite proxy routing** (zero JWTs or session identifiers in `localStorage` or `sessionStorage`).

### Key Implemented Dependencies (`backend/pom.xml`)
Managed by Spring Boot `4.1.4`:
- `org.springframework.boot:spring-boot-starter-security` (`spring-security-core`, `spring-security-config`, `spring-security-web`, `spring-security-crypto` **`7.1.4`**)
- `org.springframework.boot:spring-boot-starter-security-test` (`spring-security-test` **`7.1.4`**, `test` scope)

---

## 2. Registration Flow (`POST /api/v1/auth/register`)

1. Client fetches CSRF cookie/token via `GET /api/v1/auth/csrf`.
2. `RegisterRequest` trims `fullName` and normalizes `email` (`trim().toLowerCase(Locale.ROOT)`) in its compact constructor **before** Jakarta Bean Validation runs (`@NotBlank`, `@Email`, `@Size`, `@StrongPassword`).
3. Unknown/protected JSON fields (e.g., `role`, `id`, `isDemo`, `isActive`) are rejected (`400 VALIDATION_ERROR`) via `spring.jackson.deserialization.fail-on-unknown-properties=true`.
4. `InMemoryRateLimiter` enforces configurable per-IP registration rate limits (`429 RATE_LIMIT_EXCEEDED` with `Retry-After`).
5. Inside a single `@Transactional` boundary (`AuthService.registerUser`):
   - Checks `existsByEmailIgnoreCase(normalizedEmail)` and throws `ConflictException` (`409 CONFLICT`) on duplicates.
   - Hashes password with `BCryptPasswordEncoder` (configurable strength `SECURITY_BCRYPT_STRENGTH`, default `10`, valid `10–15`).
   - Assigns server-side defaults only: `role = USER`, `preferredCurrency = INR`, `themePreference = SYSTEM`, `budgetAlertThresholdPct = 80`, `demo = false`, `active = true`.
   - Calls `userRepository.saveAndFlush(user)` and catches `DataIntegrityViolationException` (`uq_users_email`) for safe concurrent duplicate handling.
   - Invokes `DefaultCategoryInitializer.initializeDefaultCategoriesForUser(saved)` (`Propagation.MANDATORY`), cloning all **13** active templates (`4` `INCOME`, `9` `EXPENSE`) into user-owned `categories` (`is_default = 1`).
   - Any failure rolls back **both** the user insert and category inserts atomically (verified against MariaDB `spendwise_test`).
6. Establishes an authenticated session via `AuthSessionHelper.establishAuthenticatedSession(...)`, rotating the session ID, issuing a single fresh `XSRF-TOKEN` cookie, and returning `201 Created` with `AuthUserResponse` (no `passwordHash`).

---

## 3. Authentication & Logout Sequence

### Login (`POST /api/v1/auth/login`)
1. `LoginRequest` normalizes email before validation.
2. `InMemoryRateLimiter` checks `(clientIp, normalizedEmail)` lockout status (`429 RATE_LIMIT_EXCEEDED` with `Retry-After`).
3. `AuthenticationManager` delegates to `DaoAuthenticationProvider` backed by `DatabaseUserDetailsService` and `BCryptPasswordEncoder` (`hideUserNotFoundExceptions = true`).
4. Failed attempts record a failure and return an **identical generic response**: `401 INVALID_CREDENTIALS` (`"Invalid email or password."`) for unknown emails, wrong passwords, or disabled accounts.
5. On success:
   - Resets the `(clientIp, normalizedEmail)` rate limit counter.
   - `ProviderManager` calls `CustomUserDetails.eraseCredentials()` so the BCrypt hash is wiped from memory and never retained in the HTTP session.
   - `AuthSessionHelper.establishAuthenticatedSession(...)` ensures a session exists, invokes `CompositeSessionAuthenticationStrategy` (`ChangeSessionIdAuthenticationStrategy`, single-cookie CSRF rotation strategy, and `RegisterSessionAuthenticationStrategy`), and explicitly persists the `SecurityContext` via `HttpSessionSecurityContextRepository`.
   - Returns `200 OK` with `AuthUserResponse` and fresh `Set-Cookie: SPENDWISE_SESSION=...; HttpOnly; SameSite=Lax` + single `Set-Cookie: XSRF-TOKEN=...; SameSite=Lax`.

### Current User (`GET /api/v1/auth/me`)
- Requires authenticated session (`401 UNAUTHENTICATED` otherwise).
- Resolves user ID strictly from `@AuthenticationPrincipal CustomUserDetails` (never client input).

### Logout (`POST /api/v1/auth/logout`)
- Requires authenticated session and valid CSRF token (`X-XSRF-TOKEN`).
- Removes session from `SessionRegistry`, invokes `SecurityContextLogoutHandler` (`invalidateHttpSession = true`, `clearAuthentication = true`), expires `SPENDWISE_SESSION` (`Max-Age=0; HttpOnly; SameSite=Lax`), issues a fresh `XSRF-TOKEN` cookie, and returns `204 No Content`.

---

## 4. Session & Cookie Configuration

| Cookie | Purpose | `HttpOnly` | `SameSite` | `Secure` | `Path` | Lifetime |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `SPENDWISE_SESSION` | Server-side session ID | **`true`** | `Lax` | `${SESSION_COOKIE_SECURE:false}` (`true` in prod HTTPS) | `/` | `30m` idle (`SESSION_TIMEOUT`) |
| `XSRF-TOKEN` | SPA CSRF token | `false` (SPA-readable) | `Lax` | `${SESSION_COOKIE_SECURE:false}` (`true` in prod HTTPS) | `/` | Session cookie |

Additional session hardening:
- `SessionCreationPolicy.IF_REQUIRED`
- `server.servlet.session.tracking-modes=cookie` (no URL `;jsessionid=` rewriting)
- Session fixation protection via `changeSessionId()`
- `HttpSessionEventPublisher` cleans expired/invalidated sessions from `SessionRegistry`
- `httpBasic` and `formLogin` disabled for the REST API

---

## 5. CSRF Lifecycle

- Uses Spring Security `7.1.4` native `.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))`.
- `SpaCsrfTokenRequestHandler` preserves BREACH mitigation (`XorCsrfTokenRequestAttributeHandler` for masked tokens) while accepting raw cookie values echoed in `X-XSRF-TOKEN` by the React SPA.
- Bootstrap endpoint: `GET /api/v1/auth/csrf` emits `XSRF-TOKEN` cookie and returns `{ "csrfToken": "<masked>", "headerName": "X-XSRF-TOKEN" }`.
- Rotated automatically via a single `Set-Cookie: XSRF-TOKEN=...` header on register, login, logout, and password change.
- Missing or mismatched tokens return `403 FORBIDDEN` (`ApiError` JSON, no stack trace).
- Global CSRF is **never** disabled.

---

## 6. Password Hashing & Password Policy

- Algorithm: `BCryptPasswordEncoder` (default cost `10`, configurable via `SECURITY_BCRYPT_STRENGTH` `10–15`; cost `12` recommended for production).
- Validation (`StrongPasswordValidator`):
  - Length: `8–72` characters AND `<= 72` UTF-8 bytes (guards against BCrypt's 72-byte truncation limit).
  - Requires at least 1 uppercase letter, 1 lowercase letter, 1 digit, and 1 special (non-alphanumeric, non-whitespace) character.
- Password hashes are marked `@JsonIgnore` on `User`, excluded from `toString()` on `User` and `CustomUserDetails`, erased from `CustomUserDetails` on authentication, and absent from all DTOs and responses.

---

## 7. Authorization & Profile Security

- **Default-deny** `SecurityFilterChain`: only `GET /api/v1/auth/csrf`, `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, and `GET /api/dev/status` (controller exists only under `@Profile("dev")` + `spendwise.dev.status-endpoint.enabled=true`; otherwise `404`) are public.
- All other endpoints (including future `/api/v1/categories/**`, `/api/v1/transactions/**`, `/api/v1/budgets/**`, `/api/v1/dashboard/**`, `/api/v1/analytics/**`, `/api/v1/reports/**`) require authentication (`401 UNAUTHENTICATED`).
- `ProfileController` (`/api/v1/profile`, `/api/v1/profile/password`) derives user ID exclusively from `SecurityContext` — client query params or IDs are ignored, and unknown/protected JSON fields are rejected (`400 VALIDATION_ERROR`).
- Password change (`PUT /api/v1/profile/password`):
  - Requires `currentPassword` verification (`400 BUSINESS_RULE_VIOLATION` if wrong or unchanged).
  - Blocks demo accounts (`403 FORBIDDEN`).
  - Expires **all** tracked sessions for that user in `SessionRegistry`, invalidates the current session, clears `SPENDWISE_SESSION`, rotates `XSRF-TOKEN`, and returns `204 No Content`.

---

## 8. Security Headers & Error Handling

Response headers configured on every response:
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Referrer-Policy: strict-origin-when-cross-origin`
- `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'`
- `Permissions-Policy: camera=(), microphone=(), geolocation=(), payment=()`
- `Cache-Control: no-cache, no-store, max-age=0, must-revalidate`
- `X-Trace-Id`: 12-char server-generated correlation ID (never trusts inbound client trace headers)

CORS is **disabled** by default (same-origin Vite proxy `/api -> http://localhost:8080`). When `CORS_ALLOWED_ORIGINS` is explicitly set, wildcard `*` origins are rejected at startup because credentials are enabled.

`GlobalExceptionHandler` + `ApiErrorWriter` return standardized `ApiError` JSON payloads with zero stack traces, SQL messages, class names, or secrets.

---

## 9. Login Attempt Protection & Single-Instance Limitations

`InMemoryRateLimiter` protects:
- `POST /api/v1/auth/login`: default `5` failed attempts per `(remoteAddr, normalizedEmail)` per `60s` window → `60s` lockout (`429 RATE_LIMIT_EXCEEDED` + `Retry-After`). Cleared on successful login.
- `POST /api/v1/auth/register`: default `10` requests per `remoteAddr` per `60s` window → `60s` lockout (`50` in `test` profile).
- Uses `request.getRemoteAddr()` (does not blindly trust spoofable `X-Forwarded-For`).
- Stores per-entry `expiresAt`, prunes expired entries lazily on read and before inserting new keys at capacity, and enforces a strict upper bound (`DEFAULT_MAX_TRACKED_KEYS = 10,000`), evicting non-locked oldest entries first if capacity is reached under high-cardinality spray attacks.

### Production Fail-Closed Guards
- `application-prod.properties` defaults `SESSION_COOKIE_SECURE=true` for both `server.servlet.session.cookie.secure` and `spendwise.security.cookie-secure`, and forces `spendwise.dev.status-endpoint.enabled=false`.
- `ProductionSecurityValidator` (`@Profile("prod")`) fails startup with `IllegalStateException` if either secure cookie flag is set to `false` while `prod` is active. Local HTTP `dev` remains functional.
- `DevStatusController` uses `@Profile("dev & !prod")`, ensuring `/api/dev/status` cannot be registered even when `dev` and `prod` are active simultaneously with `spendwise.dev.status-endpoint.enabled=true`.

### Known Limitations & Production Hardening Path

| Area | Phase 4 Implementation (Completed) | Future Production Hardening |
| :--- | :--- | :--- |
| Session storage & revocation | In-memory Tomcat sessions + `SessionRegistryImpl` | Spring Session backed by Redis or MariaDB (`SPRING_SESSION`) for multi-replica scaling & restart persistence |
| Rate limiting | Single-instance `InMemoryRateLimiter` (bounded map `<= 10,000` keys) | Distributed Redis/Bucket4j or API gateway / WAF rate limiting + trusted proxy header config |
| Transport security | `SESSION_COOKIE_SECURE=false` for local HTTP | Enforce HTTPS/TLS 1.2+, `SESSION_COOKIE_SECURE=true`, HSTS |
| Account lifecycle | Password change + immediate session revocation | Email verification, forgot-password reset flow (`FE-007`), optional TOTP MFA (`FE-008`) |
| Audit logging | MDC correlation ID (`X-Trace-Id`) in server logs | Dedicated security audit log table (`audit_logs`) for auth/password events |
| Demo Mode | Auth endpoint deferred to Phase 6 with demo seeding | Isolated per-visitor synthetic demo accounts (`UDD-04`) |
| BCrypt cost | Default `10` (tuned for local i3-5005U) | Increase `SECURITY_BCRYPT_STRENGTH` to `12` in production |

---

## 10. Verified Test Results (2026-12-29)

- **Backend Maven build (`mvnw.cmd -B clean verify`):** **52/52 tests passed** (`0` failures, `0` errors, `0` skipped) on Java `21.0.12.1` + MariaDB `11.4.14` (`spendwise_test`):
  - `AuthAndSecurityIntegrationTest`: `11/11` (incl. stale CSRF header rejection after register/login/logout rotation, and dual independent session revocation on password change)
  - `RegistrationRollbackIntegrationTest`: `1/1`
  - `StrongPasswordValidatorTest`: `13/13`
  - `InMemoryRateLimiterTest`: `5/5` (incl. per-entry expiration, mixed window policies, hard-bound eviction, lazy read cleanup)
  - `ProductionSecurityValidatorTest`: `5/5` (prod fail-closed on insecure session/CSRF cookie flags, valid prod, local HTTP dev)
  - `MariaDbPersistenceIntegrationTest`: `11/11` (Phase 3 regression)
  - `DevStatusController*` (5 classes, incl. `dev,prod` simultaneous-profile test): `5/5`
  - `SpendwiseBackendApplicationTests`: `1/1`
- **Live Tomcat E2E verification (`127.0.0.1:8080`, `dev` profile, `spendwise` DB):** Verified CSRF bootstrap, default-deny `401`, disabled dev status `404`, missing-CSRF `403`, register `201` + `HttpOnly; SameSite=Lax` + single rotated `XSRF-TOKEN` + 13 cloned categories, logout `204` + old session `401`, login `200` + new session ID + rotated CSRF, `/me` & `/profile` `200` with no `passwordHash`, profile update CSRF check (`403` vs `200`), password change `204` + old session `401`, re-login with new password `200`, logout `204` + old session `401`. Synthetic verification user cleanly removed (`0` users and `0` categories remaining in both `spendwise` and `spendwise_test`).
- **Frontend:** `npm run lint` (`0` errors, `0` warnings) and `npm run build` (Vite `8.4.6` production bundle) passed.
