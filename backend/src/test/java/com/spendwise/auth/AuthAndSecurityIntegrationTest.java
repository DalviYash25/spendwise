package com.spendwise.auth;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.common.TransactionType;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;
import com.spendwise.user.UserRole;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack Spring Security + MockMvc integration tests executed with real
 * security filters, real session/CSRF flows, and the isolated MariaDB 11.4
 * {@code spendwise_test} database. No mocked authentication is used.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndSecurityIntegrationTest {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";
    private static final String STRONG_PASSWORD = "Strong@Password1";
    private static final String NEW_STRONG_PASSWORD = "Newer@Password2";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InMemoryRateLimiter rateLimiter;

    @org.springframework.beans.factory.annotation.Value("${server.servlet.session.timeout}")
    private java.time.Duration configuredSessionTimeout;

    @Autowired
    private org.springframework.security.core.session.SessionRegistry sessionRegistry;

    private final java.util.List<String> trackedEmails = new java.util.ArrayList<>();

    @BeforeEach
    void resetRateLimiter() {
        rateLimiter.clearAll();
    }

    @AfterEach
    void cleanupTrackedUsersChildFirst() {
        for (String email : trackedEmails) {
            userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
                Long userId = user.getId();
                jdbcTemplate.update("DELETE FROM budgets WHERE user_id = ?", userId);
                jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", userId);
                jdbcTemplate.update("DELETE FROM categories WHERE user_id = ?", userId);
                jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
            });
        }
        trackedEmails.clear();
        rateLimiter.clearAll();
    }

    private String uniqueEmail(String prefix) {
        String email = (prefix + "-" + UUID.randomUUID() + "@test.spendwise.local").toLowerCase();
        trackedEmails.add(email);
        return email;
    }

    private Cookie fetchCsrfCookie(MockHttpSession session) throws Exception {
        MvcResult result = (session == null
            ? mockMvc.perform(get("/api/v1/auth/csrf"))
            : mockMvc.perform(get("/api/v1/auth/csrf").session(session)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.csrfToken").isNotEmpty())
            .andExpect(jsonPath("$.headerName").value(CSRF_HEADER))
            .andReturn();
        Cookie csrfCookie = result.getResponse().getCookie(CSRF_COOKIE);
        assertThat(csrfCookie).isNotNull();
        assertThat(csrfCookie.getValue()).isNotBlank();
        return csrfCookie;
    }

    private MvcResult registerViaApi(String fullName, String email, String password) throws Exception {
        Cookie csrf = fetchCsrfCookie(null);
        String body = objectMapper.writeValueAsString(java.util.Map.of(
            "fullName", fullName,
            "email", email,
            "password", password
        ));
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf)
                .header(CSRF_HEADER, csrf.getValue())
                .content(body))
            .andReturn();
    }

    private MvcResult loginViaApi(String email, String password, MockHttpSession existingSession) throws Exception {
        Cookie csrf = fetchCsrfCookie(existingSession);
        String body = objectMapper.writeValueAsString(java.util.Map.of(
            "email", email,
            "password", password
        ));
        var req = post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .cookie(csrf)
            .header(CSRF_HEADER, csrf.getValue())
            .content(body);
        if (existingSession != null) {
            req.session(existingSession);
            req.with(r -> {
                r.setRequestedSessionId(existingSession.getId());
                r.setRequestedSessionIdValid(true);
                return r;
            });
        }
        return mockMvc.perform(req).andReturn();
    }

    @Test
    void databaseIsIsolatedSpendwiseTest() {
        assertThat(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class))
            .isEqualTo("spendwise_test");
    }

    // -------------------------------------------------------------------------
    // REGISTRATION (1–10)
    // -------------------------------------------------------------------------

    @Test
    void registersUserWithNormalizedEmailBcryptHashDefaultsAndThirteenCategories() throws Exception {
        String canonicalEmail = uniqueEmail("reg");
        String rawEmail = "  " + canonicalEmail.toUpperCase() + "  ";

        MvcResult result = registerViaApi("Aarav Kulkarni", rawEmail, STRONG_PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(201);

        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain(STRONG_PASSWORD);
        assertThat(responseBody).doesNotContain("passwordHash");
        assertThat(responseBody).doesNotContain("$2a$");
        assertThat(responseBody).doesNotContain("$2b$");

        var json = objectMapper.readTree(responseBody);
        assertThat(json.get("email").asString()).isEqualTo(canonicalEmail);
        assertThat(json.get("fullName").asString()).isEqualTo("Aarav Kulkarni");
        assertThat(json.get("preferredCurrency").asString()).isEqualTo("INR");
        assertThat(json.get("themePreference").asString()).isEqualTo("SYSTEM");
        assertThat(json.get("budgetAlertThresholdPct").asInt()).isEqualTo(80);
        assertThat(json.get("isDemo").asBoolean()).isFalse();

        // DB assertions: hash, defaults, role, 13 cloned categories
        User stored = userRepository.findByEmailIgnoreCase(canonicalEmail).orElseThrow();
        assertThat(stored.getEmail()).isEqualTo(canonicalEmail);
        assertThat(stored.getRole()).isEqualTo(UserRole.USER);
        assertThat(stored.getPreferredCurrency()).isEqualTo(CurrencyCode.INR);
        assertThat(stored.getThemePreference()).isEqualTo(ThemePreference.SYSTEM);
        assertThat(stored.getBudgetAlertThresholdPct()).isEqualTo((short) 80);
        assertThat(stored.isDemo()).isFalse();
        assertThat(stored.isActive()).isTrue();
        assertThat(stored.getPasswordHash()).matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
        assertThat(passwordEncoder.matches(STRONG_PASSWORD, stored.getPasswordHash())).isTrue();
        assertThat(stored.toString()).doesNotContain(stored.getPasswordHash());

        List<Category> categories = categoryRepository.findByUserIdOrderByTypeAscNameAsc(stored.getId());
        assertThat(categories).hasSize(13);
        assertThat(categories).allMatch(Category::isDefaultCategory);
        assertThat(categories).allMatch(c -> !c.isArchived());
        assertThat(categories.stream().filter(c -> c.getType() == TransactionType.INCOME).count()).isEqualTo(4);
        assertThat(categories.stream().filter(c -> c.getType() == TransactionType.EXPENSE).count()).isEqualTo(9);

        // Session persisted immediately after registration & configured timeout is 30m
        assertThat(configuredSessionTimeout).isEqualTo(java.time.Duration.ofMinutes(30));
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/auth/me").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(canonicalEmail));
    }

    @Test
    void rejectsInvalidEmailMissingFieldsAndWeakPasswords() throws Exception {
        Cookie csrf = fetchCsrfCookie(null);

        // Invalid email
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue())
                .content("{\"fullName\":\"Test User\",\"email\":\"not-an-email\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.traceId").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors[?(@.field == 'email')]").exists());

        // Missing inputs
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue())
                .content("{\"fullName\":\"\",\"email\":\"\",\"password\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.fieldErrors.length()").isNumber());

        // Weak password
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue())
                .content("{\"fullName\":\"Test User\",\"email\":\"weak@test.spendwise.local\",\"password\":\"password\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.fieldErrors[?(@.field == 'password')]").exists());
    }

    @Test
    void rejectsDuplicateEmailAndRoleEscalationAttempts() throws Exception {
        String email = uniqueEmail("dup");
        assertThat(registerViaApi("First User", email, STRONG_PASSWORD).getResponse().getStatus()).isEqualTo(201);

        // Case-insensitive duplicate
        MvcResult dup = registerViaApi("Second User", email.toUpperCase(), STRONG_PASSWORD);
        assertThat(dup.getResponse().getStatus()).isEqualTo(409);
        assertThat(objectMapper.readTree(dup.getResponse().getContentAsString()).get("code").asString())
            .isEqualTo("CONFLICT");

        // Role escalation attempt in registration JSON
        Cookie csrf = fetchCsrfCookie(null);
        String escalatedEmail = uniqueEmail("esc");
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue())
                .content("{\"fullName\":\"Attacker\",\"email\":\"" + escalatedEmail
                    + "\",\"password\":\"" + STRONG_PASSWORD + "\",\"role\":\"ADMIN\",\"isDemo\":true}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(userRepository.findByEmailIgnoreCase(escalatedEmail)).isEmpty();
    }

    @Test
    void handlesConcurrentDuplicateRegistrationSafely() throws Exception {
        String email = uniqueEmail("race");
        Cookie csrfA = fetchCsrfCookie(null);
        Cookie csrfB = fetchCsrfCookie(null);
        String body = objectMapper.writeValueAsString(java.util.Map.of(
            "fullName", "Race User",
            "email", email,
            "password", STRONG_PASSWORD
        ));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> attemptA = () -> mockMvc.perform(post("/api/v1/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .cookie(csrfA).header(CSRF_HEADER, csrfA.getValue())
                    .content(body))
                .andReturn().getResponse().getStatus();
            Callable<Integer> attemptB = () -> mockMvc.perform(post("/api/v1/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .cookie(csrfB).header(CSRF_HEADER, csrfB.getValue())
                    .content(body))
                .andReturn().getResponse().getStatus();

            Future<Integer> f1 = pool.submit(attemptA);
            Future<Integer> f2 = pool.submit(attemptB);
            List<Integer> statuses = List.of(f1.get(), f2.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email
        )).isEqualTo(1);
    }

    // -------------------------------------------------------------------------
    // AUTHENTICATION & SESSION (11–19)
    // -------------------------------------------------------------------------

    @Test
    void loginSuccessGenericFailureSessionPersistenceFixationAndLogout() throws Exception {
        String email = uniqueEmail("authflow");
        assertThat(registerViaApi("Login User", email, STRONG_PASSWORD).getResponse().getStatus()).isEqualTo(201);

        // Wrong password vs unknown email yield identical generic 401 response
        MvcResult wrongPassword = loginViaApi(email, "Wrong@Pass9", null);
        MvcResult unknownEmail = loginViaApi("missing-" + UUID.randomUUID() + "@test.spendwise.local", STRONG_PASSWORD, null);

        assertThat(wrongPassword.getResponse().getStatus()).isEqualTo(401);
        assertThat(unknownEmail.getResponse().getStatus()).isEqualTo(401);
        var wpJson = objectMapper.readTree(wrongPassword.getResponse().getContentAsString());
        var ueJson = objectMapper.readTree(unknownEmail.getResponse().getContentAsString());
        assertThat(wpJson.get("code").asString()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(ueJson.get("code").asString()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wpJson.get("message").asString()).isEqualTo(ueJson.get("message").asString());

        // Session fixation check: simulate an existing pre-login session (isNew=false)
        MockHttpSession preLoginSession = new MockHttpSession();
        preLoginSession.setNew(false);
        String originalSessionId = preLoginSession.getId();

        MvcResult loginResult = loginViaApi("  " + email.toUpperCase() + " ", STRONG_PASSWORD, preLoginSession);
        assertThat(loginResult.getResponse().getStatus()).isEqualTo(200);
        assertThat(loginResult.getResponse().getContentAsString()).doesNotContain("passwordHash");

        MockHttpSession authenticatedSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(authenticatedSession).isNotNull();
        assertThat(authenticatedSession.getId()).isNotEqualTo(originalSessionId);

        // Session persists across multiple requests
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/v1/auth/me").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
        }

        // Token refreshed after login
        Cookie postLoginCsrf = loginResult.getResponse().getCookie(CSRF_COOKIE);
        assertThat(postLoginCsrf).isNotNull();
        assertThat(postLoginCsrf.getValue()).isNotBlank();

        // Logout invalidates session and refreshes CSRF token
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                .session(authenticatedSession)
                .cookie(postLoginCsrf)
                .header(CSRF_HEADER, postLoginCsrf.getValue()))
            .andExpect(status().isNoContent())
            .andReturn();

        assertThat(authenticatedSession.isInvalid()).isTrue();
        Cookie postLogoutCsrf = logoutResult.getResponse().getCookie(CSRF_COOKIE);
        assertThat(postLogoutCsrf).isNotNull();
        assertThat(postLogoutCsrf.getValue()).isNotEqualTo(postLoginCsrf.getValue());

        // Accessing protected endpoint without active session returns 401
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        // Verify expired session is rejected with 401 UNAUTHENTICATED
        MvcResult reLogin = loginViaApi(email, STRONG_PASSWORD, null);
        MockHttpSession expiringSession = (MockHttpSession) reLogin.getRequest().getSession(false);
        var info = sessionRegistry.getSessionInformation(expiringSession.getId());
        assertThat(info).isNotNull();
        info.expireNow();
        mockMvc.perform(get("/api/v1/auth/me").session(expiringSession))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    // -------------------------------------------------------------------------
    // CSRF (20–24)
    // -------------------------------------------------------------------------

    @Test
    void enforcesCsrfOnMissingInvalidValidAndRefreshesAfterLoginAndLogout() throws Exception {
        String email = uniqueEmail("csrf");
        Cookie initialCsrf = fetchCsrfCookie(null);

        // Missing CSRF token -> 403
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Invalid CSRF token -> 403
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(initialCsrf)
                .header(CSRF_HEADER, "invalid-token-value")
                .content("{\"email\":\"" + email + "\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Valid CSRF token accepted on registration
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(initialCsrf)
                .header(CSRF_HEADER, initialCsrf.getValue())
                .content("{\"fullName\":\"CSRF User\",\"email\":\"" + email + "\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isCreated())
            .andReturn();

        Cookie afterRegCsrf = regResult.getResponse().getCookie(CSRF_COOKIE);
        assertThat(afterRegCsrf).isNotNull();
        assertThat(afterRegCsrf.getValue()).isNotEqualTo(initialCsrf.getValue());

        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);

        // Stale pre-registration CSRF header rejected when client holds the new cookie
        mockMvc.perform(put("/api/v1/profile")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(afterRegCsrf)
                .header(CSRF_HEADER, initialCsrf.getValue())
                .content("{\"fullName\":\"Stale CSRF\",\"preferredCurrency\":\"INR\",\"themePreference\":\"LIGHT\",\"budgetAlertThresholdPct\":80}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Logout with refreshed CSRF works; returns a new CSRF token
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                .session(session)
                .cookie(afterRegCsrf)
                .header(CSRF_HEADER, afterRegCsrf.getValue()))
            .andExpect(status().isNoContent())
            .andReturn();

        Cookie afterLogoutCsrf = logoutResult.getResponse().getCookie(CSRF_COOKIE);
        assertThat(afterLogoutCsrf).isNotNull();
        assertThat(afterLogoutCsrf.getValue()).isNotEqualTo(afterRegCsrf.getValue());

        // Stale post-registration CSRF header rejected when client holds post-logout cookie
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(afterLogoutCsrf)
                .header(CSRF_HEADER, afterRegCsrf.getValue())
                .content("{\"email\":\"" + email + "\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Login with valid post-logout CSRF rotates token again; stale header rejected
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(afterLogoutCsrf)
                .header(CSRF_HEADER, afterLogoutCsrf.getValue())
                .content("{\"email\":\"" + email + "\",\"password\":\"" + STRONG_PASSWORD + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        Cookie afterLoginCsrf = loginResult.getResponse().getCookie(CSRF_COOKIE);
        assertThat(afterLoginCsrf).isNotNull();
        assertThat(afterLoginCsrf.getValue()).isNotEqualTo(afterLogoutCsrf.getValue());

        MockHttpSession loginSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        mockMvc.perform(put("/api/v1/profile")
                .session(loginSession)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(afterLoginCsrf)
                .header(CSRF_HEADER, afterLogoutCsrf.getValue())
                .content("{\"fullName\":\"Stale After Login\",\"preferredCurrency\":\"INR\",\"themePreference\":\"LIGHT\",\"budgetAlertThresholdPct\":80}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    // -------------------------------------------------------------------------
    // PROFILE (25–32)
    // -------------------------------------------------------------------------

    @Test
    void profileRetrievalUpdateProtectedFieldRejectionAndCrossUserIsolation() throws Exception {
        String emailA = uniqueEmail("profA");
        String emailB = uniqueEmail("profB");
        MvcResult regA = registerViaApi("User Alpha", emailA, STRONG_PASSWORD);
        MvcResult regB = registerViaApi("User Beta", emailB, STRONG_PASSWORD);
        assertThat(regA.getResponse().getStatus()).isEqualTo(201);
        assertThat(regB.getResponse().getStatus()).isEqualTo(201);

        User userB = userRepository.findByEmailIgnoreCase(emailB).orElseThrow();
        MockHttpSession sessionA = (MockHttpSession) regA.getRequest().getSession(false);
        Cookie csrfA = regA.getResponse().getCookie(CSRF_COOKIE);

        // Unauthenticated profile access -> 401
        mockMvc.perform(get("/api/v1/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        // Authenticated profile retrieval (no passwordHash)
        MvcResult getRes = mockMvc.perform(get("/api/v1/profile").session(sessionA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(emailA))
            .andExpect(jsonPath("$.role").value("USER"))
            .andReturn();
        assertThat(getRes.getResponse().getContentAsString()).doesNotContain("passwordHash");

        // Cross-user query param ignored — still returns User Alpha only
        mockMvc.perform(get("/api/v1/profile").param("userId", String.valueOf(userB.getId())).session(sessionA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(emailA));

        // Valid profile update
        MvcResult updateRes = mockMvc.perform(put("/api/v1/profile")
                .session(sessionA)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrfA).header(CSRF_HEADER, csrfA.getValue())
                .content("{\"fullName\":\"User Alpha Updated\",\"preferredCurrency\":\"USD\",\"themePreference\":\"DARK\",\"budgetAlertThresholdPct\":90}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("User Alpha Updated"))
            .andExpect(jsonPath("$.preferredCurrency").value("USD"))
            .andExpect(jsonPath("$.themePreference").value("DARK"))
            .andExpect(jsonPath("$.budgetAlertThresholdPct").value(90))
            .andReturn();
        assertThat(updateRes.getResponse().getContentAsString()).doesNotContain("passwordHash");

        // User Beta unaffected
        assertThat(userRepository.findById(userB.getId()).orElseThrow().getFullName()).isEqualTo("User Beta");

        // Protected field modification rejected (role, id, email)
        mockMvc.perform(put("/api/v1/profile")
                .session(sessionA)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrfA).header(CSRF_HEADER, csrfA.getValue())
                .content("{\"fullName\":\"Hacked\",\"preferredCurrency\":\"INR\",\"themePreference\":\"LIGHT\",\"budgetAlertThresholdPct\":80,\"role\":\"ADMIN\",\"id\":" + userB.getId() + "}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        User reloadedA = userRepository.findByEmailIgnoreCase(emailA).orElseThrow();
        assertThat(reloadedA.getRole()).isEqualTo(UserRole.USER);
        assertThat(reloadedA.getFullName()).isEqualTo("User Alpha Updated");
    }

    @Test
    void passwordChangeValidatesCurrentPasswordAndRevokesAllActiveSessions() throws Exception {
        String email = uniqueEmail("pwdchg");
        assertThat(registerViaApi("Password User", email, STRONG_PASSWORD).getResponse().getStatus()).isEqualTo(201);

        // Create two independently authenticated sessions for the same user
        MvcResult login1 = loginViaApi(email, STRONG_PASSWORD, null);
        MvcResult login2 = loginViaApi(email, STRONG_PASSWORD, null);
        MockHttpSession session1 = (MockHttpSession) login1.getRequest().getSession(false);
        MockHttpSession session2 = (MockHttpSession) login2.getRequest().getSession(false);
        assertThat(session1).isNotNull();
        assertThat(session2).isNotNull();
        assertThat(session1.getId()).isNotEqualTo(session2.getId());
        Cookie csrf1 = login1.getResponse().getCookie(CSRF_COOKIE);

        // Confirm both sessions are independently valid before password change
        mockMvc.perform(get("/api/v1/profile").session(session1)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/profile").session(session2)).andExpect(status().isOk());

        // Incorrect current password rejected (400 BUSINESS_RULE_VIOLATION)
        mockMvc.perform(put("/api/v1/profile/password")
                .session(session1)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf1).header(CSRF_HEADER, csrf1.getValue())
                .content("{\"currentPassword\":\"Wrong@Pass1\",\"newPassword\":\"" + NEW_STRONG_PASSWORD
                    + "\",\"confirmPassword\":\"" + NEW_STRONG_PASSWORD + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        // Correct current password changes hash and invalidates both sessions
        mockMvc.perform(put("/api/v1/profile/password")
                .session(session1)
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(csrf1).header(CSRF_HEADER, csrf1.getValue())
                .content("{\"currentPassword\":\"" + STRONG_PASSWORD + "\",\"newPassword\":\"" + NEW_STRONG_PASSWORD
                    + "\",\"confirmPassword\":\"" + NEW_STRONG_PASSWORD + "\"}"))
            .andExpect(status().isNoContent());

        assertThat(session1.isInvalid()).isTrue();

        // Both previously authenticated sessions are revoked
        mockMvc.perform(get("/api/v1/auth/me").session(session2))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/profile").session(session2))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        // Old password rejected; new password accepted
        assertThat(loginViaApi(email, STRONG_PASSWORD, null).getResponse().getStatus()).isEqualTo(401);
        assertThat(loginViaApi(email, NEW_STRONG_PASSWORD, null).getResponse().getStatus()).isEqualTo(200);
    }

    // -------------------------------------------------------------------------
    // ADDITIONAL SECURITY (33–35 + Headers)
    // -------------------------------------------------------------------------

    @Test
    void enforcesDefaultDenySecurityHeadersAndSafeErrorPayloads() throws Exception {
        List<String> protectedPaths = List.of(
            "/api/v1/auth/me",
            "/api/v1/profile",
            "/api/v1/categories",
            "/api/v1/transactions",
            "/api/v1/budgets",
            "/api/v1/dashboard/summary",
            "/api/v1/analytics/income-vs-expense",
            "/api/v1/reports/monthly",
            "/api/dev/other"
        );

        for (String path : protectedPaths) {
            MvcResult res = mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().exists("X-Trace-Id"))
                .andReturn();

            String body = res.getResponse().getContentAsString();
            assertThat(body).doesNotContain("java.lang.");
            assertThat(body).doesNotContain("org.springframework.");
            assertThat(body).doesNotContain("SQL");
            assertThat(body).doesNotContain("at com.spendwise");
        }
    }

    @Test
    void rateLimitsRepeatedFailedLoginsWith429AndRetryAfter() throws Exception {
        String email = uniqueEmail("ratelimit");
        assertThat(registerViaApi("Rate Limited", email, STRONG_PASSWORD).getResponse().getStatus()).isEqualTo(201);

        // Default test max-attempts = 5
        for (int i = 0; i < 5; i++) {
            assertThat(loginViaApi(email, "Bad@Pass1", null).getResponse().getStatus()).isEqualTo(401);
        }

        MvcResult blocked = loginViaApi(email, "Bad@Pass1", null);
        assertThat(blocked.getResponse().getStatus()).isEqualTo(429);
        assertThat(blocked.getResponse().getHeader("Retry-After")).isNotBlank();
        assertThat(objectMapper.readTree(blocked.getResponse().getContentAsString()).get("code").asString())
            .isEqualTo("RATE_LIMIT_EXCEEDED");
    }
}
