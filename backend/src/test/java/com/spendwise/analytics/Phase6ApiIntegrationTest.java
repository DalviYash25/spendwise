package com.spendwise.analytics;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

import com.spendwise.budget.BudgetService;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.report.ReportService;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.user.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack integration tests for Phase 6 Budget, Dashboard, Analytics,
 * Reports/CSV, and Health APIs against isolated MariaDB 11.4 {@code spendwise_test}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase6ApiIntegrationTest {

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
    private TransactionRepository transactionRepository;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private EntityManager entityManager;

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

        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        Cookie initialCsrf = csrfRes.getResponse().getCookie(CSRF_COOKIE);
        String body = objectMapper.writeValueAsString(Map.of(
            "fullName", "Phase6 " + prefix,
            "email", email,
            "password", PASSWORD
        ));
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .cookie(initialCsrf).header(CSRF_HEADER, initialCsrf.getValue())
                .content(body))
            .andExpect(status().isCreated())
            .andReturn();
        Long userId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("id").asLong();
        return new AuthContext(
            email,
            userId,
            (MockHttpSession) regRes.getRequest().getSession(false),
            regRes.getResponse().getCookie(CSRF_COOKIE)
        );
    }

    private long findCategoryId(AuthContext ctx, String name, String type) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/categories")
                .param("type", type).param("includeArchived", "true").session(ctx.session()))
            .andExpect(status().isOk()).andReturn();
        for (JsonNode item : objectMapper.readTree(res.getResponse().getContentAsString())) {
            if (name.equalsIgnoreCase(item.get("name").asString())) {
                return item.get("id").asLong();
            }
        }
        throw new AssertionError("Category not found: " + name);
    }

    private long createTxn(
        AuthContext ctx, long catId, String type, String amount, String title, String desc, String date, String method
    ) throws Exception {
        var map = new LinkedHashMap<String, Object>();
        map.put("categoryId", catId);
        map.put("type", type);
        map.put("amount", amount);
        map.put("title", title);
        if (desc != null) {
            map.put("description", desc);
        }
        map.put("transactionDate", date);
        map.put("paymentMethod", method);
        MvcResult res = mockMvc.perform(post("/api/v1/transactions")
                .session(ctx.session()).cookie(ctx.csrf()).header(CSRF_HEADER, ctx.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(map)))
            .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createBudget(AuthContext ctx, long catId, int year, int month, String limit) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "categoryId", catId,
            "budgetYear", year,
            "budgetMonth", month,
            "amountLimit", limit
        ));
        MvcResult res = mockMvc.perform(post("/api/v1/budgets")
                .session(ctx.session()).cookie(ctx.csrf()).header(CSRF_HEADER, ctx.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    // -------------------------------------------------------------------------
    // HEALTH (56)
    // -------------------------------------------------------------------------

    @Test
    void healthEndpointReturnsUpWithoutExposingSensitiveDetails() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("spendwise-api"))
            .andExpect(jsonPath("$.database").value("UP"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andReturn();

        String body = res.getResponse().getContentAsString();
        assertThat(body).doesNotContain("jdbc:");
        assertThat(body).doesNotContain("password");
        assertThat(body).doesNotContain("spendwise_test_user");
        assertThat(body).doesNotContain("C:\\");
    }

    // -------------------------------------------------------------------------
    // BUDGETS (1–18)
    // -------------------------------------------------------------------------

    @Test
    void budgetCrudCalculationsThresholdsConcurrentDuplicateArchivedAndIsolation() throws Exception {
        AuthContext userA = registerAndAuthenticate("budA");
        AuthContext userB = registerAndAuthenticate("budB");

        long salaryId = findCategoryId(userA, "Salary", "INCOME");
        long foodId = findCategoryId(userA, "Food & Dining", "EXPENSE");
        long utilitiesId = findCategoryId(userA, "Utilities", "EXPENSE");
        long transportId = findCategoryId(userA, "Transport", "EXPENSE");

        // Custom alert threshold = 75%
        mockMvc.perform(put("/api/v1/profile")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Phase6 budA\",\"preferredCurrency\":\"INR\",\"themePreference\":\"LIGHT\",\"budgetAlertThresholdPct\":75}"))
            .andExpect(status().isOk());

        // Reject INCOME category, zero, negative, foreign category
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + salaryId + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"5000.00\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + foodId + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"0.00\"}"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + foodId + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"-10.00\"}"))
            .andExpect(status().isBadRequest());

        long userBFood = findCategoryId(userB, "Food & Dining", "EXPENSE");
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + userBFood + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"1000.00\"}"))
            .andExpect(status().isNotFound());

        // Create budgets + transactions driving ON_TRACK, WARNING (75%), EXCEEDED (125%)
        long foodBudgetId = createBudget(userA, foodId, 2026, 12, "4000.00");
        createBudget(userA, utilitiesId, 2026, 12, "2000.00");
        long txn1 = createTxn(userA, foodId, "EXPENSE", "5000.00", "Dining", null, "2026-12-10", "UPI");
        createTxn(userA, utilitiesId, "EXPENSE", "1500.00", "Power", null, "2026-12-15", "UPI");
        // Jan 1 next year must NOT leak into Dec 2026
        createTxn(userA, foodId, "EXPENSE", "999.00", "New Year Dinner", null, "2027-01-01", "UPI");

        mockMvc.perform(get("/api/v1/budgets/{id}", foodBudgetId).session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amountLimit").value("4000.00"))
            .andExpect(jsonPath("$.spentAmount").value("5000.00"))
            .andExpect(jsonPath("$.remainingAmount").value("-1000.00"))
            .andExpect(jsonPath("$.overspentAmount").value("1000.00"))
            .andExpect(jsonPath("$.utilizationPercent").value("125.00"))
            .andExpect(jsonPath("$.status").value("EXCEEDED"));

        mockMvc.perform(get("/api/v1/budgets").param("year", "2026").param("month", "12").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.alertThresholdPct").value(75))
            .andExpect(jsonPath("$.totalBudgetLimit").value("6000.00"))
            .andExpect(jsonPath("$.totalSpent").value("6500.00"))
            .andExpect(jsonPath("$.totalRemaining").value("-500.00"))
            .andExpect(jsonPath("$.totalOverspent").value("500.00"))
            .andExpect(jsonPath("$.items[?(@.categoryName=='Utilities')].status").value("WARNING"));

        // Duplicate rejected + concurrent duplicate race [201, 409]
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + foodId + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"3000.00\"}"))
            .andExpect(status().isConflict());

        String raceBody = "{\"categoryId\":" + transportId + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"1500.00\"}";
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> c = () -> mockMvc.perform(post("/api/v1/budgets")
                    .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                    .contentType(MediaType.APPLICATION_JSON).content(raceBody))
                .andReturn().getResponse().getStatus();
            Future<Integer> f1 = pool.submit(c);
            Future<Integer> f2 = pool.submit(c);
            assertThat(List.of(f1.get(), f2.get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }

        // Update budget -> 6000.00 => 5000 / 6000 = 83.33% WARNING
        mockMvc.perform(put("/api/v1/budgets/{id}", foodBudgetId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amountLimit\":\"6000.00\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.utilizationPercent").value("83.33"))
            .andExpect(jsonPath("$.status").value("WARNING"));

        // Archived category preserves historical budget
        mockMvc.perform(patch("/api/v1/categories/{id}/archive", utilitiesId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON).content("{\"archived\":true}"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/budgets").param("year", "2026").param("month", "12").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.categoryName=='Utilities')].categoryArchived").value(true));

        // Copy budgets to Jan 2027 (skips archived Utilities, copies active Food & Transport)
        mockMvc.perform(post("/api/v1/budgets/copy")
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sourceYear\":2026,\"sourceMonth\":12,\"targetYear\":2027,\"targetMonth\":1,\"overwriteExisting\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.copiedCount").value(2))
            .andExpect(jsonPath("$.skippedCount").value(1));

        // Cross-user GET/PUT/DELETE -> 404
        mockMvc.perform(get("/api/v1/budgets/{id}", foodBudgetId).session(userB.session())).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/budgets/{id}", foodBudgetId)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amountLimit\":\"100.00\"}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/budgets/{id}", foodBudgetId)
                .session(userB.session()).cookie(userB.csrf()).header(CSRF_HEADER, userB.csrf().getValue()))
            .andExpect(status().isNotFound());

        // Delete budget preserves linked transaction
        mockMvc.perform(delete("/api/v1/budgets/{id}", foodBudgetId)
                .session(userA.session()).cookie(userA.csrf()).header(CSRF_HEADER, userA.csrf().getValue()))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/transactions/{id}", txn1).session(userA.session())).andExpect(status().isOk());
    }

    // -------------------------------------------------------------------------
    // DASHBOARD & ANALYTICS (19–34)
    // -------------------------------------------------------------------------

    @Test
    void dashboardAndAnalyticsAccuracyBoundariesLeapYearAndLargeAggregates() throws Exception {
        AuthContext emptyUser = registerAndAuthenticate("empty");
        AuthContext userA = registerAndAuthenticate("anA");
        AuthContext userB = registerAndAuthenticate("anB");

        // Empty dataset returns zeros and null savings rate (no fabricated stats)
        mockMvc.perform(get("/api/v1/dashboard/summary").param("year", "2026").param("month", "12").session(emptyUser.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allTime.totalIncome").value("0.00"))
            .andExpect(jsonPath("$.allTime.totalExpense").value("0.00"))
            .andExpect(jsonPath("$.allTime.availableBalance").value("0.00"))
            .andExpect(jsonPath("$.monthlySummary.savingsRatePercent").doesNotExist())
            .andExpect(jsonPath("$.recentTransactions.length()").value(0));

        long salaryA = findCategoryId(userA, "Salary", "INCOME");
        long foodA = findCategoryId(userA, "Food & Dining", "EXPENSE");
        long rentA = findCategoryId(userA, "Rent & Housing", "EXPENSE");
        long salaryB = findCategoryId(userB, "Salary", "INCOME");

        // User B noise must never leak into User A aggregates
        createTxn(userB, salaryB, "INCOME", "999999.00", "User B Income", null, "2026-12-10", "BANK_TRANSFER");

        // Leap-year Feb 2024 boundary check (29 days!)
        createTxn(userA, foodA, "EXPENSE", "290.00", "Leap Day Dinner", null, "2024-02-29", "UPI");
        // Year transition: Dec 2025 vs Jan 2026
        createTxn(userA, salaryA, "INCOME", "50000.00", "Dec Salary", null, "2025-12-31", "BANK_TRANSFER");
        createTxn(userA, rentA, "EXPENSE", "60000.00", "Jan Advance Rent", null, "2026-01-01", "BANK_TRANSFER");

        // Dashboard all-time (50000 - 60290 = -10290.00) vs Jan 2026 monthly (0 - 60000 = -60000.00)
        mockMvc.perform(get("/api/v1/dashboard/summary")
                .param("year", "2026").param("month", "1").param("recentLimit", "5").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allTime.totalIncome").value("50000.00"))
            .andExpect(jsonPath("$.allTime.totalExpense").value("60290.00"))
            .andExpect(jsonPath("$.allTime.availableBalance").value("-10290.00"))
            .andExpect(jsonPath("$.allTime.transactionCount").value(3))
            .andExpect(jsonPath("$.monthlySummary.income").value("0.00"))
            .andExpect(jsonPath("$.monthlySummary.expense").value("60000.00"))
            .andExpect(jsonPath("$.monthlySummary.netSavings").value("-60000.00"))
            .andExpect(jsonPath("$.monthlySummary.savingsRatePercent").doesNotExist());

        // Leap-year monthly summary divides 290.00 / 29 days = 10.00
        mockMvc.perform(get("/api/v1/analytics/monthly-summary")
                .param("year", "2024").param("month", "2").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expense").value("290.00"))
            .andExpect(jsonPath("$.averageDailyExpense").value("10.00"))
            .andExpect(jsonPath("$.topExpenseCategory.categoryName").value("Food & Dining"));

        // Daily trends include leap day 2024-02-29 with zero-filled days
        mockMvc.perform(get("/api/v1/analytics/spending-trends")
                .param("granularity", "DAILY").param("type", "EXPENSE")
                .param("startDate", "2024-02-27").param("endDate", "2024-03-01").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.points.length()").value(4))
            .andExpect(jsonPath("$.points[2].period").value("2024-02-29"))
            .andExpect(jsonPath("$.points[2].amount").value("290.00"));

        // Income vs expense across year transition
        mockMvc.perform(get("/api/v1/analytics/income-vs-expense")
                .param("startDate", "2025-12-01").param("endDate", "2026-01-31").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.series.length()").value(2))
            .andExpect(jsonPath("$.series[0].income").value("50000.00"))
            .andExpect(jsonPath("$.series[1].expense").value("60000.00"));

        // Compare with zero previous-period denominator returns null percents (never Infinity/NaN)
        mockMvc.perform(get("/api/v1/analytics/compare")
                .param("currentStart", "2026-01-01").param("currentEnd", "2026-01-31")
                .param("previousStart", "2025-11-01").param("previousEnd", "2025-11-30")
                .session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.delta.expenseAmount").value("60000.00"))
            .andExpect(jsonPath("$.delta.expensePercent").doesNotExist())
            .andExpect(jsonPath("$.delta.incomePercent").doesNotExist());

        // Aggregate exceeding individual DECIMAL(15,2) max (2 x 9,999,999,999,999.99)
        AuthContext whale = registerAndAuthenticate("whale");
        long whaleSalary = findCategoryId(whale, "Salary", "INCOME");
        createTxn(whale, whaleSalary, "INCOME", "9999999999999.99", "Big1", null, "2026-12-01", "BANK_TRANSFER");
        createTxn(whale, whaleSalary, "INCOME", "9999999999999.99", "Big2", null, "2026-12-02", "BANK_TRANSFER");
        mockMvc.perform(get("/api/v1/dashboard/summary")
                .param("year", "2026").param("month", "12").session(whale.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.allTime.totalIncome").value("19999999999999.98"))
            .andExpect(jsonPath("$.monthlySummary.income").value("19999999999999.98"));

        // Invalid date range rejected
        mockMvc.perform(get("/api/v1/analytics/category-breakdown")
                .param("startDate", "2026-12-31").param("endDate", "2026-12-01").session(userA.session()))
            .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // REPORTS & CSV EXPORT (35–43, 53–55)
    // -------------------------------------------------------------------------

    @Test
    void reportsAndCsvExportSafetyUnicodeFilteringAndRowLimit() throws Exception {
        AuthContext userA = registerAndAuthenticate("repA");
        AuthContext userB = registerAndAuthenticate("repB");

        long salaryA = findCategoryId(userA, "Salary", "INCOME");
        long foodA = findCategoryId(userA, "Food & Dining", "EXPENSE");
        long foodB = findCategoryId(userB, "Food & Dining", "EXPENSE");

        createTxn(userA, salaryA, "INCOME", "40000.00", "Salary", "Monthly credit", "2026-12-01", "BANK_TRANSFER");
        createTxn(userA, foodA, "EXPENSE", "450.50", "=SUM(A1:A2), \"Cafe\"", "Line1\nLine2 — पुणे", "2026-12-05", "UPI");
        createTxn(userA, foodA, "EXPENSE", "120.00", "  +cmd|' /C calc'!A0", "@note", "2026-12-06", "CASH");
        createTxn(userB, foodB, "EXPENSE", "9999.00", "User B Secret", null, "2026-12-06", "UPI");

        // Filtered summary matches exact user A values only
        mockMvc.perform(get("/api/v1/reports/transactions/summary")
                .param("startDate", "2026-12-01").param("endDate", "2026-12-31").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recordCount").value(3))
            .andExpect(jsonPath("$.totalIncome").value("40000.00"))
            .andExpect(jsonPath("$.totalExpense").value("570.50"))
            .andExpect(jsonPath("$.netCashFlow").value("39429.50"));

        // Monthly report JSON
        mockMvc.perform(get("/api/v1/reports/monthly")
                .param("year", "2026").param("month", "12").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.income").value("40000.00"))
            .andExpect(jsonPath("$.paymentMethodBreakdown.length()").value(3));

        // CSV download checks
        MvcResult csvRes = mockMvc.perform(get("/api/v1/reports/transactions/export")
                .param("type", "EXPENSE").session(userA.session()))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment; filename=\"spendwise-transactions-")))
            .andReturn();

        String csv = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("Date,Type,Category,Title,Payment Method,Amount (INR),Description\r\n");
        assertThat(csv).contains("\"'=SUM(A1:A2), \"\"Cafe\"\"\"");
        assertThat(csv).contains("\"Line1\nLine2 — पुणे\"");
        // TransactionRequest trims leading whitespace; CsvSanitizer still neutralizes leading '+'
        assertThat(csv).contains("'+cmd|' /C calc'!A0");
        assertThat(csv).contains("'@note");
        assertThat(csv).contains(",450.50,");
        assertThat(csv).doesNotContain("User B Secret");
        assertThat(csv).doesNotContain("passwordHash");

        // Export size limit enforced cleanly
        ReportService cappedReport = new ReportService(transactionRepository, analyticsService, budgetService, entityManager, 2);
        assertThatThrownBy(() -> cappedReport.exportTransactionsCsv(
                userA.userId(), null, null, null, null, null, null, null, null))
            .isInstanceOf(BusinessRuleViolationException.class)
            .hasMessageContaining("maximum allowed limit of 2 rows");

        // Private endpoints require auth (53)
        mockMvc.perform(get("/api/v1/budgets")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/dashboard/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/monthly-summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/transactions/export")).andExpect(status().isUnauthorized());

        // CSRF required on budget create (54)
        mockMvc.perform(post("/api/v1/budgets")
                .session(userA.session()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":" + foodA + ",\"budgetYear\":2026,\"budgetMonth\":12,\"amountLimit\":\"1000.00\"}"))
            .andExpect(status().isForbidden());
    }
}
