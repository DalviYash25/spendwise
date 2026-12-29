package com.spendwise.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.spendwise.budget.Budget;
import com.spendwise.budget.BudgetRepository;
import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack integration tests for Phase 5 Category and Transaction APIs using
 * real Spring Security filters, real session/CSRF flows, and the isolated
 * MariaDB 11.4 {@code spendwise_test} database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryAndTransactionApiIntegrationTest {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";
    private static final String PASSWORD = "Strong@Password1";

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
    private BudgetRepository budgetRepository;

    @Autowired
    private InMemoryRateLimiter rateLimiter;

    private final List<String> trackedEmails = new ArrayList<>();

    private record AuthContext(String email, Long userId, MockHttpSession session, Cookie csrf) {
    }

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

    private AuthContext registerAndAuthenticate(String prefix) throws Exception {
        String email = (prefix + "-" + UUID.randomUUID() + "@test.spendwise.local").toLowerCase();
        trackedEmails.add(email);

        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        Cookie initialCsrf = csrfRes.getResponse().getCookie(CSRF_COOKIE);
        assertThat(initialCsrf).isNotNull();

        String body = objectMapper.writeValueAsString(Map.of(
            "fullName", "Test " + prefix,
            "email", email,
            "password", PASSWORD
        ));
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(initialCsrf)
                .header(CSRF_HEADER, initialCsrf.getValue())
                .content(body))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode json = objectMapper.readTree(regRes.getResponse().getContentAsString());
        Long userId = json.get("id").asLong();
        MockHttpSession session = (MockHttpSession) regRes.getRequest().getSession(false);
        Cookie rotatedCsrf = regRes.getResponse().getCookie(CSRF_COOKIE);
        assertThat(session).isNotNull();
        assertThat(rotatedCsrf).isNotNull();
        return new AuthContext(email, userId, session, rotatedCsrf);
    }

    private long findCategoryId(AuthContext ctx, String name, String type) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/categories")
                .param("type", type)
                .param("includeArchived", "true")
                .session(ctx.session()))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode list = objectMapper.readTree(res.getResponse().getContentAsString());
        for (JsonNode item : list) {
            if (name.equalsIgnoreCase(item.get("name").asString())) {
                return item.get("id").asLong();
            }
        }
        throw new AssertionError("Category not found: " + name + " (" + type + ")");
    }

    private long createCustomCategory(AuthContext ctx, String name, String type, String icon, String color)
        throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "name", name,
            "type", type,
            "icon", icon,
            "colorHex", color
        ));
        MvcResult res = mockMvc.perform(post("/api/v1/categories")
                .session(ctx.session())
                .cookie(ctx.csrf())
                .header(CSRF_HEADER, ctx.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createTransaction(
        AuthContext ctx,
        long categoryId,
        String type,
        String amount,
        String title,
        String description,
        String date,
        String paymentMethod
    ) throws Exception {
        var payload = new java.util.LinkedHashMap<String, Object>();
        payload.put("categoryId", categoryId);
        payload.put("type", type);
        payload.put("amount", amount);
        payload.put("title", title);
        if (description != null) {
            payload.put("description", description);
        }
        payload.put("transactionDate", date);
        payload.put("paymentMethod", paymentMethod);

        MvcResult res = mockMvc.perform(post("/api/v1/transactions")
                .session(ctx.session())
                .cookie(ctx.csrf())
                .header(CSRF_HEADER, ctx.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    // -------------------------------------------------------------------------
    // CATEGORY TESTS (Scenarios 1–12 + concurrent duplicate)
    // -------------------------------------------------------------------------

    @Test
    void categoryCrudDefaultProtectionDuplicatesAndConcurrentCreate() throws Exception {
        AuthContext userA = registerAndAuthenticate("catA");

        // 1. Retrieve default categories (4 INCOME, 9 EXPENSE = 13 total)
        mockMvc.perform(get("/api/v1/categories").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(13));
        mockMvc.perform(get("/api/v1/categories").param("type", "INCOME").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(4));
        mockMvc.perform(get("/api/v1/categories").param("type", "EXPENSE").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(9));

        // 2 & 3. Create custom INCOME and EXPENSE categories
        long bonusId = createCustomCategory(userA, "  Year-End   Bonus ", "INCOME", "award", "#10b981");
        long subsId = createCustomCategory(userA, "Subscriptions", "EXPENSE", "repeat", "#6366f1");

        // Verify normalization
        mockMvc.perform(get("/api/v1/categories/{id}", bonusId).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Year-End Bonus"))
            .andExpect(jsonPath("$.colorHex").value("#10B981"))
            .andExpect(jsonPath("$.isDefault").value(false))
            .andExpect(jsonPath("$.isArchived").value(false));

        // 4 & 5. Reject invalid name, invalid type, invalid icon/color
        mockMvc.perform(post("/api/v1/categories")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"A\",\"type\":\"EXPENSE\",\"icon\":\"tag\",\"colorHex\":\"#123456\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/categories")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Valid\",\"type\":\"TRANSFER\",\"icon\":\"tag\",\"colorHex\":\"#123456\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // 6. Reject duplicate (case-insensitive)
        mockMvc.perform(post("/api/v1/categories")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"subscriptions\",\"type\":\"EXPENSE\",\"icon\":\"repeat\",\"colorHex\":\"#6366F1\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Reject immutable type change on PUT
        mockMvc.perform(put("/api/v1/categories/{id}", subsId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Subs\",\"type\":\"INCOME\",\"icon\":\"repeat\",\"colorHex\":\"#6366F1\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // 7. Update permitted fields
        mockMvc.perform(put("/api/v1/categories/{id}", subsId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Digital Subscriptions\",\"icon\":\"credit-card\",\"colorHex\":\"#4F46E5\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Digital Subscriptions"))
            .andExpect(jsonPath("$.icon").value("credit-card"))
            .andExpect(jsonPath("$.colorHex").value("#4F46E5"));

        // Archive & unarchive behavior
        mockMvc.perform(patch("/api/v1/categories/{id}/archive", subsId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"archived\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isArchived").value(true));

        // Archived category excluded by default, included with includeArchived=true
        MvcResult activeOnly = mockMvc.perform(get("/api/v1/categories").session(userA.session()))
            .andExpect(status().isOk()).andReturn();
        assertThat(activeOnly.getResponse().getContentAsString()).doesNotContain("Digital Subscriptions");

        MvcResult withArchived = mockMvc.perform(get("/api/v1/categories")
                .param("includeArchived", "true").session(userA.session()))
            .andExpect(status().isOk()).andReturn();
        assertThat(withArchived.getResponse().getContentAsString()).contains("Digital Subscriptions");

        // Unarchive & delete unused custom category -> 204
        mockMvc.perform(patch("/api/v1/categories/{id}/archive", subsId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"archived\":false}"))
            .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/categories/{id}", subsId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isNoContent());

        // 8. Default category hard delete blocked -> 409 CONFLICT
        long salaryId = findCategoryId(userA, "Salary", "INCOME");
        mockMvc.perform(delete("/api/v1/categories/{id}", salaryId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Concurrent duplicate category creation race -> [201, 409]
        String raceBody = "{\"name\":\"Hobbies\",\"type\":\"EXPENSE\",\"icon\":\"star\",\"colorHex\":\"#EC4899\"}";
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> c1 = () -> mockMvc.perform(post("/api/v1/categories")
                    .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                    .contentType(MediaType.APPLICATION_JSON).content(raceBody))
                .andReturn().getResponse().getStatus();
            Future<Integer> f1 = pool.submit(c1);
            Future<Integer> f2 = pool.submit(c1);
            assertThat(List.of(f1.get(), f2.get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesDeletionRestrictionsForTransactionAndBudgetReferencedCategories() throws Exception {
        AuthContext userA = registerAndAuthenticate("catRef");
        long customTxnCat = createCustomCategory(userA, "Coffee Runs", "EXPENSE", "coffee", "#D97706");
        long customBudgetCat = createCustomCategory(userA, "Gadgets", "EXPENSE", "cpu", "#2563EB");

        // Link transaction to customTxnCat
        long txnId = createTransaction(
            userA, customTxnCat, "EXPENSE", "250.00", "Espresso", "Morning coffee", "2026-12-20", "UPI"
        );
        mockMvc.perform(delete("/api/v1/categories/{id}", customTxnCat)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));

        // After deleting referencing transaction, category delete succeeds
        mockMvc.perform(delete("/api/v1/transactions/{id}", txnId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/categories/{id}", customTxnCat)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isNoContent());

        // Link budget to customBudgetCat -> delete blocked
        User owner = userRepository.findById(userA.userId()).orElseThrow();
        Category budgetCat = categoryRepository.findByIdAndUserId(customBudgetCat, userA.userId()).orElseThrow();
        budgetRepository.saveAndFlush(new Budget(owner, budgetCat, 2026, (short) 12, new BigDecimal("5000.00")));
        mockMvc.perform(delete("/api/v1/categories/{id}", customBudgetCat)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    // -------------------------------------------------------------------------
    // TRANSACTION CRUD, PRECISION & VALIDATION (Scenarios 13–24)
    // -------------------------------------------------------------------------

    @Test
    void transactionCrudExactMonetaryPrecisionAndBusinessValidation() throws Exception {
        AuthContext userA = registerAndAuthenticate("txnCrud");
        long salaryId = findCategoryId(userA, "Salary", "INCOME");
        long foodId = findCategoryId(userA, "Food & Dining", "EXPENSE");
        long archivedCat = createCustomCategory(userA, "Legacy Expense", "EXPENSE", "archive", "#64748B");

        // 13 & 14. Create INCOME and EXPENSE with exact decimal precision (incl. min, max, 1-decimal normalization)
        long incId = createTransaction(
            userA, salaryId, "INCOME", "9999999999999.99", "Large Salary", "Precision max", "2026-12-01", "BANK_TRANSFER"
        );
        long expMinId = createTransaction(
            userA, foodId, "EXPENSE", "0.01", "Rounding test", null, "2026-12-02", "CASH"
        );
        long expNormId = createTransaction(
            userA, foodId, "EXPENSE", "1250.5", "Cafe lunch", "Team split", "2026-12-03", "UPI"
        );

        // 15 & 21. Verify exact fixed two-decimal JSON string serialization
        mockMvc.perform(get("/api/v1/transactions/{id}", incId).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("9999999999999.99"))
            .andExpect(jsonPath("$.type").value("INCOME"))
            .andExpect(jsonPath("$.categoryName").value("Salary"));
        mockMvc.perform(get("/api/v1/transactions/{id}", expMinId).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("0.01"));
        mockMvc.perform(get("/api/v1/transactions/{id}", expNormId).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("1250.50"));

        // 16. Edit transaction
        mockMvc.perform(put("/api/v1/transactions/{id}", expNormId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + foodId + ",\"type\":\"EXPENSE\",\"amount\":\"1300.75\","
                    + "\"title\":\"Dinner at cafe\",\"description\":\"Updated note\","
                    + "\"transactionDate\":\"2026-12-04\",\"paymentMethod\":\"CREDIT_CARD\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value("1300.75"))
            .andExpect(jsonPath("$.title").value("Dinner at cafe"))
            .andExpect(jsonPath("$.paymentMethod").value("CREDIT_CARD"));

        // 18, 19, 20. Reject zero, negative, excessive precision, over-max, raw float number
        List<String> invalidAmounts = List.of(
            "\"0\"", "\"0.00\"", "\"-10.50\"", "\"10.123\"", "\"10.000\"", "\"10000000000000.00\"",
            "\"1e3\"", "\"abc\"", "450.50"
        );
        for (String badAmount : invalidAmounts) {
            mockMvc.perform(post("/api/v1/transactions")
                    .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"categoryId\":" + foodId + ",\"type\":\"EXPENSE\",\"amount\":" + badAmount
                        + ",\"title\":\"Bad\",\"transactionDate\":\"2026-12-05\",\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        // 22. Reject non-existent category -> 404
        mockMvc.perform(post("/api/v1/transactions")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":999999999,\"type\":\"EXPENSE\",\"amount\":\"100.00\","
                    + "\"title\":\"Ghost cat\",\"transactionDate\":\"2026-12-05\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 23. Reject category type mismatch -> 400 BUSINESS_RULE_VIOLATION
        mockMvc.perform(post("/api/v1/transactions")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + salaryId + ",\"type\":\"EXPENSE\",\"amount\":\"100.00\","
                    + "\"title\":\"Mismatch\",\"transactionDate\":\"2026-12-05\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        // Reject archived category on new creation -> 400
        mockMvc.perform(patch("/api/v1/categories/{id}/archive", archivedCat)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"archived\":true}"))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/transactions")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + archivedCat + ",\"type\":\"EXPENSE\",\"amount\":\"100.00\","
                    + "\"title\":\"Archived\",\"transactionDate\":\"2026-12-05\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        // 17. Delete transaction -> 204, subsequent GET -> 404
        mockMvc.perform(delete("/api/v1/transactions/{id}", expMinId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/transactions/{id}", expMinId).session(userA.session()))
            .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // FILTERING, SEARCH, SORTING & PAGINATION (Scenarios 28–39)
    // -------------------------------------------------------------------------

    @Test
    void filteringSearchLikeEscapingSortingAndPagination() throws Exception {
        AuthContext userA = registerAndAuthenticate("filterA");
        long salaryId = findCategoryId(userA, "Salary", "INCOME");
        long foodId = findCategoryId(userA, "Food & Dining", "EXPENSE");
        long transportId = findCategoryId(userA, "Transport", "EXPENSE");

        createTransaction(userA, salaryId, "INCOME", "50000.00", "Monthly Salary", "Direct deposit", "2026-12-01", "BANK_TRANSFER");
        createTransaction(userA, foodId, "EXPENSE", "450.00", "Cafe 50% off", "Team_lunch special", "2026-12-10", "UPI");
        createTransaction(userA, foodId, "EXPENSE", "450.00", "Groceries stop", "Backslash \\ path", "2026-12-10", "DEBIT_CARD");
        createTransaction(userA, transportId, "EXPENSE", "1200.00", "Flight booking", "500 miles bonus", "2026-12-15", "CREDIT_CARD");
        createTransaction(userA, foodId, "EXPENSE", "800.00", "Dinner", "Family meal", "2026-11-20", "CASH");

        // 28. Date range filter
        mockMvc.perform(get("/api/v1/transactions")
                .param("startDate", "2026-12-01").param("endDate", "2026-12-10")
                .session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(3));

        // 29, 30, 31. Category, type, paymentMethod filters
        mockMvc.perform(get("/api/v1/transactions").param("categoryId", String.valueOf(transportId)).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/transactions").param("type", "INCOME").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/transactions").param("paymentMethod", "UPI").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));

        // 32. Search title & description case-insensitively
        mockMvc.perform(get("/api/v1/transactions").param("search", "DIRECT DEPOSIT").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].title").value("Monthly Salary"));

        // 33. Escape SQL LIKE special chars: '%', '_', '\'
        mockMvc.perform(get("/api/v1/transactions").param("search", "50%").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].title").value("Cafe 50% off"));
        mockMvc.perform(get("/api/v1/transactions").param("search", "team_lunch").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/transactions").param("search", "\\").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));

        // 34 & 35. Pagination metadata & deterministic secondary sort tie-breaking
        MvcResult page0 = mockMvc.perform(get("/api/v1/transactions")
                .param("page", "0").param("size", "2").param("sort", "amount,asc")
                .session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(5))
            .andExpect(jsonPath("$.totalPages").value(3))
            .andExpect(jsonPath("$.first").value(true))
            .andExpect(jsonPath("$.last").value(false))
            .andReturn();
        JsonNode p0Content = objectMapper.readTree(page0.getResponse().getContentAsString()).get("content");
        assertThat(p0Content.get(0).get("id").asLong()).isLessThan(p0Content.get(1).get("id").asLong());

        // 36. Unsupported sort field & invalid direction rejected
        mockMvc.perform(get("/api/v1/transactions").param("sort", "id;DROP TABLE users;--").session(userA.session()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
        mockMvc.perform(get("/api/v1/transactions").param("sort", "amount,sideways").session(userA.session()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        // 37. Invalid page size & invalid date/amount ranges rejected
        mockMvc.perform(get("/api/v1/transactions").param("size", "101").session(userA.session()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/transactions").param("page", "-1").session(userA.session()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/transactions")
                .param("startDate", "2026-12-20").param("endDate", "2026-12-01")
                .session(userA.session()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/transactions")
                .param("minAmount", "500.00").param("maxAmount", "100.00")
                .session(userA.session()))
            .andExpect(status().isBadRequest());

        // 38 & 39. Combined filters & empty result set
        mockMvc.perform(get("/api/v1/transactions")
                .param("type", "EXPENSE")
                .param("categoryId", String.valueOf(foodId))
                .param("startDate", "2026-12-01")
                .param("endDate", "2026-12-31")
                .param("minAmount", "400.00")
                .param("maxAmount", "500.00")
                .session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/transactions").param("search", "NO_SUCH_MATCH_XYZ").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0))
            .andExpect(jsonPath("$.content.length()").value(0));
    }

    // -------------------------------------------------------------------------
    // OWNERSHIP, CSRF, MASS ASSIGNMENT & SAFE ERRORS (Scenarios 9–11, 24–27, 40–47)
    // -------------------------------------------------------------------------

    @Test
    void enforcesCrossUserIsolationCsrfAndRejectsProtectedFields() throws Exception {
        AuthContext userA = registerAndAuthenticate("isoA");
        AuthContext userB = registerAndAuthenticate("isoB");

        long catA = createCustomCategory(userA, "Private A", "EXPENSE", "lock", "#EF4444");
        long txnA = createTransaction(
            userA, catA, "EXPENSE", "999.00", "Secret A", "Private note", "2026-12-12", "UPI"
        );

        // 9, 10, 11. Cross-user category read/update/archive/delete -> 404
        mockMvc.perform(get("/api/v1/categories/{id}", catA).session(userB.session()))
            .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/categories/{id}", catA)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Stolen\",\"icon\":\"tag\",\"colorHex\":\"#000000\"}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/categories/{id}/archive", catA)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"archived\":true}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/categories/{id}", catA)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue()))
            .andExpect(status().isNotFound());

        // 24. Cross-user category in transaction creation -> 404
        mockMvc.perform(post("/api/v1/transactions")
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + catA + ",\"type\":\"EXPENSE\",\"amount\":\"10.00\","
                    + "\"title\":\"IDOR\",\"transactionDate\":\"2026-12-12\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isNotFound());

        // 25, 26, 27. Cross-user transaction read/update/delete -> 404
        mockMvc.perform(get("/api/v1/transactions/{id}", txnA).session(userB.session()))
            .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/transactions/{id}", txnA)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + catA + ",\"type\":\"EXPENSE\",\"amount\":\"1.00\","
                    + "\"title\":\"Hijack\",\"transactionDate\":\"2026-12-12\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/transactions/{id}", txnA)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue()))
            .andExpect(status().isNotFound());

        // 44. Cross-user transactions never exposed via filtering
        mockMvc.perform(get("/api/v1/transactions").param("categoryId", String.valueOf(catA)).session(userB.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));

        // 40. Unauthenticated requests rejected -> 401
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/transactions")).andExpect(status().isUnauthorized());

        // 41 & 42. Missing & invalid CSRF token rejected -> 403
        mockMvc.perform(post("/api/v1/categories")
                .session(userA.session()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"NoCsrf\",\"type\":\"EXPENSE\",\"icon\":\"tag\",\"colorHex\":\"#123456\"}"))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/transactions")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, "wrong-csrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + catA + ",\"type\":\"EXPENSE\",\"amount\":\"10.00\","
                    + "\"title\":\"BadCsrf\",\"transactionDate\":\"2026-12-12\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isForbidden());

        // 43. Protected userId field in JSON request body rejected -> 400
        MvcResult badFieldRes = mockMvc.perform(post("/api/v1/transactions")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + userB.userId() + ",\"categoryId\":" + catA + ",\"type\":\"EXPENSE\","
                    + "\"amount\":\"10.00\",\"title\":\"Injected\",\"transactionDate\":\"2026-12-12\",\"paymentMethod\":\"UPI\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andReturn();

        // 47. No sensitive info leaked in error response
        String errorBody = badFieldRes.getResponse().getContentAsString();
        assertThat(errorBody).doesNotContain("java.lang.");
        assertThat(errorBody).doesNotContain("org.springframework.");
        assertThat(errorBody).doesNotContain("tools.jackson.");
        assertThat(errorBody).doesNotContain("at com.spendwise");
    }
}
