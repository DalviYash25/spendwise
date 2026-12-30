package com.spendwise.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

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

import com.spendwise.category.CategoryRepository;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoModeIntegrationTest {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private DemoService demoService;

    @Autowired
    private DemoProperties demoProperties;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private InMemoryRateLimiter rateLimiter;

    private final List<Long> trackedUserIds = new ArrayList<>();

    @BeforeEach
    void resetRateLimiter() {
        rateLimiter.clearAll();
    }

    @AfterEach
    void cleanupTrackedChildFirst() {
        for (Long userId : trackedUserIds) {
            jdbcTemplate.update("DELETE FROM budgets WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM categories WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        trackedUserIds.clear();
        rateLimiter.clearAll();
    }

    private Cookie fetchCsrf() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        return res.getResponse().getCookie(CSRF_COOKIE);
    }

    private MvcResult startDemo() throws Exception {
        Cookie csrf = fetchCsrf();
        return mockMvc.perform(post("/api/v1/auth/demo")
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.isDemo").value(true))
            .andReturn();
    }

    @Test
    void demoAccountsAreIsolatedSeededRestrictedAndResettable() throws Exception {
        // CSRF required on demo creation
        mockMvc.perform(post("/api/v1/auth/demo")).andExpect(status().isForbidden());

        MvcResult demoRes1 = startDemo();
        MvcResult demoRes2 = startDemo();

        JsonNode d1 = objectMapper.readTree(demoRes1.getResponse().getContentAsString());
        JsonNode d2 = objectMapper.readTree(demoRes2.getResponse().getContentAsString());
        Long id1 = d1.get("id").asLong();
        Long id2 = d2.get("id").asLong();
        trackedUserIds.add(id1);
        trackedUserIds.add(id2);

        assertThat(id1).isNotEqualTo(id2);
        assertThat(d1.get("email").asString()).isNotEqualTo(d2.get("email").asString());
        assertThat(demoRes1.getResponse().getContentAsString()).doesNotContain("passwordHash");

        MockHttpSession sess1 = (MockHttpSession) demoRes1.getRequest().getSession(false);
        MockHttpSession sess2 = (MockHttpSession) demoRes2.getRequest().getSession(false);
        Cookie csrf1 = demoRes1.getResponse().getCookie(CSRF_COOKIE);

        // Synthetic data initialized (13 categories, > 40 transactions, 6 budgets)
        mockMvc.perform(get("/api/v1/categories").session(sess1))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(13));
        mockMvc.perform(get("/api/v1/budgets").session(sess1))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(6));

        MvcResult txns1 = mockMvc.perform(get("/api/v1/transactions").session(sess1))
            .andExpect(status().isOk()).andReturn();
        long txnId1 = objectMapper.readTree(txns1.getResponse().getContentAsString())
            .get("content").get(0).get("id").asLong();

        // Demo 2 cannot access Demo 1's transaction
        mockMvc.perform(get("/api/v1/transactions/{id}", txnId1).session(sess2))
            .andExpect(status().isNotFound());

        // Demo password change blocked -> 403
        mockMvc.perform(put("/api/v1/profile/password")
                .session(sess1).cookie(csrf1).header(CSRF_HEADER, csrf1.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"Anything@1\",\"newPassword\":\"Newer@Pass2\",\"confirmPassword\":\"Newer@Pass2\"}"))
            .andExpect(status().isForbidden());

        // Demo reset succeeds cleanly
        mockMvc.perform(post("/api/v1/demo/reset")
                .session(sess1).cookie(csrf1).header(CSRF_HEADER, csrf1.getValue()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.seededBudgets").value(6));

        // Regular (non-demo) user blocked from demo reset -> 403
        String realEmail = "real-" + UUID.randomUUID() + "@test.spendwise.local";
        Cookie realCsrf = fetchCsrf();
        MvcResult realReg = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(realCsrf).header(CSRF_HEADER, realCsrf.getValue())
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", "Real User", "email", realEmail, "password", "Strong@Password1"
                ))))
            .andExpect(status().isCreated()).andReturn();
        Long realId = objectMapper.readTree(realReg.getResponse().getContentAsString()).get("id").asLong();
        trackedUserIds.add(realId);
        MockHttpSession realSess = (MockHttpSession) realReg.getRequest().getSession(false);
        Cookie realPostCsrf = realReg.getResponse().getCookie(CSRF_COOKIE);

        mockMvc.perform(post("/api/v1/demo/reset")
                .session(realSess).cookie(realPostCsrf).header(CSRF_HEADER, realPostCsrf.getValue()))
            .andExpect(status().isForbidden());
    }

    @Test
    void expiredDemoRejectedAndCleanupPreservesRealAccounts() throws Exception {
        // Create a real user older than demo TTL (explicitly in UTC to match Hibernate DATETIME(3))
        String realEmail = "real-old-" + UUID.randomUUID() + "@test.spendwise.local";
        User realUser = userRepository.saveAndFlush(new User("Real Old", realEmail, passwordEncoder.encode("Strong@Password1")));
        trackedUserIds.add(realUser.getId());
        jdbcTemplate.update(
            "UPDATE users SET created_at = TIMESTAMPADD(MINUTE, -120, UTC_TIMESTAMP(3)) WHERE id = ?",
            realUser.getId()
        );

        // Create a demo account via API and backdate created_at past TTL in UTC
        MvcResult demoRes = startDemo();
        Long demoId = objectMapper.readTree(demoRes.getResponse().getContentAsString()).get("id").asLong();
        trackedUserIds.add(demoId);
        MockHttpSession demoSess = (MockHttpSession) demoRes.getRequest().getSession(false);
        jdbcTemplate.update(
            "UPDATE users SET created_at = TIMESTAMPADD(MINUTE, -120, UTC_TIMESTAMP(3)) WHERE id = ?",
            demoId
        );

        // Accessing protected endpoint with expired demo session -> 401 and session invalidated
        mockMvc.perform(get("/api/v1/dashboard/summary").session(demoSess))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        assertThat(demoSess.isInvalid()).isTrue();

        // Cleanup removes expired demo account ONLY and preserves real user
        int removed = demoService.cleanupExpiredDemoAccounts();
        assertThat(removed).isGreaterThanOrEqualTo(1);
        assertThat(userRepository.findById(demoId)).isEmpty();
        assertThat(categoryRepository.findByUserIdOrderByTypeAscNameAsc(demoId)).isEmpty();
        assertThat(userRepository.findById(realUser.getId())).isPresent();
    }

    @Test
    void demoCreationRespectsMaxActiveAccountCap() {
        int originalCap = demoProperties.getMaxActiveAccounts();
        try {
            demoProperties.setMaxActiveAccounts(1);
            User first = demoService.createIsolatedDemoAccount("10.0.0.1");
            trackedUserIds.add(first.getId());

            assertThatThrownBy(() -> demoService.createIsolatedDemoAccount("10.0.0.2"))
                .isInstanceOf(com.spendwise.common.exception.TooManyRequestsException.class);
        } finally {
            demoProperties.setMaxActiveAccounts(originalCap);
        }
    }

    @Test
    void expiredDemoSessionCanStartFreshDemoSessionWithout401() throws Exception {
        MvcResult firstDemo = startDemo();
        Long firstId = objectMapper.readTree(firstDemo.getResponse().getContentAsString()).get("id").asLong();
        trackedUserIds.add(firstId);
        MockHttpSession expiredSess = (MockHttpSession) firstDemo.getRequest().getSession(false);

        jdbcTemplate.update(
            "UPDATE users SET created_at = TIMESTAMPADD(MINUTE, -120, UTC_TIMESTAMP(3)) WHERE id = ?",
            firstId
        );

        Cookie csrf = fetchCsrf();
        MvcResult freshDemo = mockMvc.perform(post("/api/v1/auth/demo")
                .session(expiredSess)
                .cookie(csrf).header(CSRF_HEADER, csrf.getValue()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.isDemo").value(true))
            .andReturn();

        Long freshId = objectMapper.readTree(freshDemo.getResponse().getContentAsString()).get("id").asLong();
        trackedUserIds.add(freshId);
        assertThat(freshId).isNotEqualTo(firstId);
    }

    @Test
    void concurrentDemoCreationStrictlyEnforcesMaxActiveAccountCap() throws Exception {
        int originalCap = demoProperties.getMaxActiveAccounts();
        demoProperties.setMaxActiveAccounts(2);
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Long> createdIds = new CopyOnWriteArrayList<>();
        AtomicInteger rejectedCount = new AtomicInteger(0);

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final String ip = "10.99.0." + (i + 1);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        User u = demoService.createIsolatedDemoAccount(ip);
                        createdIds.add(u.getId());
                    } catch (com.spendwise.common.exception.TooManyRequestsException ex) {
                        rejectedCount.incrementAndGet();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> f : futures) {
                f.get();
            }

            trackedUserIds.addAll(createdIds);
            assertThat(createdIds).hasSize(2);
            assertThat(rejectedCount.get()).isEqualTo(threads - 2);
        } finally {
            pool.shutdownNow();
            demoProperties.setMaxActiveAccounts(originalCap);
        }
    }
}
