package com.spendwise.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.spendwise.budget.Budget;
import com.spendwise.budget.BudgetRepository;
import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.category.DefaultCategoryTemplate;
import com.spendwise.category.DefaultCategoryTemplateRepository;
import com.spendwise.common.TransactionType;
import com.spendwise.transaction.PaymentMethod;
import com.spendwise.transaction.Transaction;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Genuine integration tests executed against the isolated MariaDB 11.4 LTS
 * {@code spendwise_test} database. Never substitutes H2 or mocked repositories.
 *
 * <p>Cleanup strategy: each test tracks created user IDs and removes records
 * explicitly in child-first order (budgets -> transactions -> categories -> users).
 * Seeded {@code default_category_templates} rows are never mutated.
 */
@SpringBootTest
@ActiveProfiles("test")
class MariaDbPersistenceIntegrationTest {

    private static final String DUMMY_PASSWORD_HASH = "$2a$10$syntheticHashForPersistenceTestOnly0000000000000000000";

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DefaultCategoryTemplateRepository templateRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    private final java.util.List<Long> createdUserIds = new java.util.ArrayList<>();

    @AfterEach
    void cleanupCreatedUsersChildFirst() {
        for (Long userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM budgets WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM categories WHERE user_id = ?", userId);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }
        createdUserIds.clear();
    }

    private User createAndTrackUser(String prefix) {
        String email = prefix + "-" + UUID.randomUUID() + "@test.spendwise.local";
        User saved = userRepository.saveAndFlush(new User("Test User " + prefix, email, DUMMY_PASSWORD_HASH));
        createdUserIds.add(saved.getId());
        return saved;
    }

    private Category createCategory(User user, String name, TransactionType type) {
        return categoryRepository.saveAndFlush(new Category(user, name, type, "tag", "#0F766E", false));
    }

    @Test
    void connectedToIsolatedSpendwiseTestDatabaseOnMariaDb114() {
        String activeDatabase = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        String serverVersion = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);

        assertThat(activeDatabase).isEqualTo("spendwise_test");
        assertThat(serverVersion).startsWith("11.4.");
    }

    @Test
    void flywayMigrationsAppliedAndValidateCleanlyOnRepeat() {
        MigrationInfo[] applied = flyway.info().applied();
        assertThat(applied).hasSizeGreaterThanOrEqualTo(2);
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(applied[1].getVersion().getVersion()).isEqualTo("2");
        assertThat(applied).allSatisfy(info -> assertThat(info.getState().isApplied()).isTrue());

        // Repeat validation must succeed with no checksum/schema drift
        flyway.validate();
    }

    @Test
    void defaultCategoryTemplatesSeededWithFourIncomeAndNineExpense() {
        List<DefaultCategoryTemplate> allActive = templateRepository
            .findByActiveTrueOrderByTypeAscSortOrderAscNameAsc();
        List<DefaultCategoryTemplate> income = templateRepository
            .findByActiveTrueAndTypeOrderBySortOrderAscNameAsc(TransactionType.INCOME);
        List<DefaultCategoryTemplate> expense = templateRepository
            .findByActiveTrueAndTypeOrderBySortOrderAscNameAsc(TransactionType.EXPENSE);

        assertThat(allActive).hasSize(13);
        assertThat(income).hasSize(4);
        assertThat(expense).hasSize(9);
        assertThat(income).extracting(DefaultCategoryTemplate::getName)
            .containsExactly("Salary", "Freelance", "Investment", "Other Income");
        assertThat(expense).extracting(DefaultCategoryTemplate::getName)
            .containsExactly(
                "Food & Dining", "Groceries", "Rent & Housing", "Transport",
                "Utilities", "Healthcare", "Shopping", "Entertainment", "Education"
            );
    }

    @Test
    void persistsAllCoreEntitiesAndTimestampsInUtc() {
        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS).minusSeconds(2);
        User user = createAndTrackUser("persist");
        Category food = createCategory(user, "Food & Dining", TransactionType.EXPENSE);
        Transaction txn = transactionRepository.saveAndFlush(new Transaction(
            user, food, TransactionType.EXPENSE, new BigDecimal("450.75"),
            "Cafe Lunch", LocalDate.of(2026, 12, 27), PaymentMethod.UPI
        ));
        Budget budget = budgetRepository.saveAndFlush(new Budget(
            user, food, 2026, (short) 12, new BigDecimal("6000.00")
        ));
        Instant after = Instant.now().truncatedTo(ChronoUnit.MILLIS).plusSeconds(2);

        User reloadedUser = userRepository.findByEmailIgnoreCase(user.getEmail().toUpperCase()).orElseThrow();
        assertThat(reloadedUser.getId()).isEqualTo(user.getId());
        assertThat(reloadedUser.getCreatedAt()).isBetween(before, after);
        assertThat(reloadedUser.getUpdatedAt()).isBetween(before, after);
        assertThat(reloadedUser.toString()).doesNotContain(DUMMY_PASSWORD_HASH);

        assertThat(food.getId()).isNotNull();
        assertThat(food.getCreatedAt()).isBetween(before, after);

        Transaction reloadedTxn = transactionRepository.findByIdAndUserId(txn.getId(), user.getId()).orElseThrow();
        assertThat(reloadedTxn.getAmount()).isEqualByComparingTo("450.75");
        assertThat(reloadedTxn.getAmount().scale()).isEqualTo(2);
        assertThat(reloadedTxn.getCreatedAt()).isBetween(before, after);

        Budget reloadedBudget = budgetRepository.findByIdAndUserId(budget.getId(), user.getId()).orElseThrow();
        assertThat(reloadedBudget.getAmountLimit()).isEqualByComparingTo("6000.00");
        assertThat(reloadedBudget.getAmountLimit().scale()).isEqualTo(2);
        assertThat(reloadedBudget.getCreatedAt()).isBetween(before, after);
    }

    @Test
    void decimalPrecisionAndScalePreservedForLargeAmounts() {
        User user = createAndTrackUser("decimal");
        Category salary = createCategory(user, "Salary", TransactionType.INCOME);
        BigDecimal exactLarge = new BigDecimal("9999999999999.99");

        Transaction txn = transactionRepository.saveAndFlush(new Transaction(
            user, salary, TransactionType.INCOME, exactLarge,
            "Precision Check", LocalDate.of(2026, 12, 27), PaymentMethod.BANK_TRANSFER
        ));

        BigDecimal stored = jdbcTemplate.queryForObject(
            "SELECT amount FROM transactions WHERE id = ?", BigDecimal.class, txn.getId()
        );
        assertThat(stored).isEqualTo(exactLarge);
        assertThat(stored.scale()).isEqualTo(2);
    }

    @Test
    void uniqueConstraintsEnforcedForEmailCategoryAndBudget() {
        User user = createAndTrackUser("unique");

        // Duplicate email (case-insensitive)
        assertThatThrownBy(() -> userRepository.saveAndFlush(
            new User("Dup", user.getEmail().toUpperCase(), DUMMY_PASSWORD_HASH)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Duplicate category (user, type, name)
        Category food = createCategory(user, "Groceries", TransactionType.EXPENSE);
        assertThatThrownBy(() -> createCategory(user, "groceries", TransactionType.EXPENSE))
            .isInstanceOf(DataIntegrityViolationException.class);

        // Duplicate monthly budget (user, category, year, month)
        budgetRepository.saveAndFlush(new Budget(user, food, 2026, (short) 12, new BigDecimal("5000.00")));
        assertThatThrownBy(() -> budgetRepository.saveAndFlush(
            new Budget(user, food, 2026, (short) 12, new BigDecimal("7000.00"))
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void foreignKeyIntegrityAndCrossUserCategoryRejected() {
        User userA = createAndTrackUser("userA");
        User userB = createAndTrackUser("userB");
        Category catB = createCategory(userB, "Transport", TransactionType.EXPENSE);

        // Non-existent user_id
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO categories (user_id, name, type, icon, color_hex) VALUES (?, ?, ?, ?, ?)",
            999999999L, "Ghost", "EXPENSE", "tag", "#64748B"
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Cross-user category reference in transaction (composite FK)
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO transactions (user_id, category_id, type, amount, title, transaction_date, payment_method) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
            userA.getId(), catB.getId(), "EXPENSE", new BigDecimal("100.00"), "IDOR", LocalDate.now(), "UPI"
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Cross-user category reference in budget (composite FK)
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO budgets (user_id, category_id, category_type, budget_year, budget_month, amount_limit) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
            userA.getId(), catB.getId(), "EXPENSE", 2026, 12, new BigDecimal("1000.00")
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void incomeExpenseTypeMismatchRejectedByCompositeForeignKey() {
        User user = createAndTrackUser("mismatch");
        Category salaryIncome = createCategory(user, "Salary", TransactionType.INCOME);
        Category foodExpense = createCategory(user, "Food", TransactionType.EXPENSE);

        // EXPENSE transaction pointing to INCOME category
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO transactions (user_id, category_id, type, amount, title, transaction_date, payment_method) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
            user.getId(), salaryIncome.getId(), "EXPENSE", new BigDecimal("250.00"), "Mismatch", LocalDate.now(), "CASH"
        )).isInstanceOf(DataIntegrityViolationException.class);

        // INCOME transaction pointing to EXPENSE category
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO transactions (user_id, category_id, type, amount, title, transaction_date, payment_method) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
            user.getId(), foodExpense.getId(), "INCOME", new BigDecimal("250.00"), "Mismatch2", LocalDate.now(), "CASH"
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Budget pointing to INCOME category
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO budgets (user_id, category_id, category_type, budget_year, budget_month, amount_limit) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
            user.getId(), salaryIncome.getId(), "EXPENSE", 2026, 12, new BigDecimal("2000.00")
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void zeroAndNegativeMonetaryAmountsRejectedByCheckConstraints() {
        User user = createAndTrackUser("checks");
        Category food = createCategory(user, "Food", TransactionType.EXPENSE);

        // Transaction zero & negative
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO transactions (user_id, category_id, type, amount, title, transaction_date, payment_method) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
            user.getId(), food.getId(), "EXPENSE", new BigDecimal("0.00"), "Zero", LocalDate.now(), "UPI"
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO transactions (user_id, category_id, type, amount, title, transaction_date, payment_method) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)",
            user.getId(), food.getId(), "EXPENSE", new BigDecimal("-10.50"), "Negative", LocalDate.now(), "UPI"
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Budget zero & negative
        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO budgets (user_id, category_id, category_type, budget_year, budget_month, amount_limit) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
            user.getId(), food.getId(), "EXPENSE", 2026, 12, new BigDecimal("0.00")
        )).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
            "INSERT INTO budgets (user_id, category_id, category_type, budget_year, budget_month, amount_limit) "
                + "VALUES (?, ?, ?, ?, ?, ?)",
            user.getId(), food.getId(), "EXPENSE", 2026, 12, new BigDecimal("-500.00")
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void userScopedRepositoriesIsolateRecordsAcrossUsers() {
        User userA = createAndTrackUser("isoA");
        User userB = createAndTrackUser("isoB");
        Category catA = createCategory(userA, "Bills", TransactionType.EXPENSE);
        Category catB = createCategory(userB, "Bills", TransactionType.EXPENSE);

        Transaction txnA = transactionRepository.saveAndFlush(new Transaction(
            userA, catA, TransactionType.EXPENSE, new BigDecimal("900.00"),
            "Electricity", LocalDate.of(2026, 12, 10), PaymentMethod.UPI
        ));
        Budget budgetA = budgetRepository.saveAndFlush(new Budget(
            userA, catA, 2026, (short) 12, new BigDecimal("3000.00")
        ));

        assertThat(categoryRepository.findByIdAndUserId(catA.getId(), userB.getId())).isEmpty();
        assertThat(categoryRepository.findByUserIdOrderByTypeAscNameAsc(userB.getId()))
            .extracting(Category::getId).containsExactly(catB.getId());

        Page<Transaction> userBTxns = transactionRepository
            .findByUserIdOrderByTransactionDateDescIdDesc(userB.getId(), PageRequest.of(0, 10));
        assertThat(userBTxns.getContent()).isEmpty();
        assertThat(transactionRepository.findByIdAndUserId(txnA.getId(), userB.getId())).isEmpty();

        assertThat(budgetRepository.findByIdAndUserId(budgetA.getId(), userB.getId())).isEmpty();
        assertThat(budgetRepository.findByUserIdAndBudgetYearAndBudgetMonthOrderByIdAsc(
            userB.getId(), 2026, (short) 12
        )).isEmpty();
    }

    @Test
    void deletionRestrictionsAndChildFirstDeletionBehaveSafely() {
        User user = createAndTrackUser("delete");
        Category cat = createCategory(user, "Shopping", TransactionType.EXPENSE);
        Transaction txn = transactionRepository.saveAndFlush(new Transaction(
            user, cat, TransactionType.EXPENSE, new BigDecimal("1200.00"),
            "Shoes", LocalDate.of(2026, 12, 15), PaymentMethod.DEBIT_CARD
        ));
        budgetRepository.saveAndFlush(new Budget(user, cat, 2026, (short) 12, new BigDecimal("4000.00")));

        // Direct category delete blocked while referenced by transaction/budget
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM categories WHERE id = ?", cat.getId()))
            .isInstanceOf(DataIntegrityViolationException.class);

        // Direct user delete blocked while child rows exist (no ambiguous multi-path cascade)
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM users WHERE id = ?", user.getId()))
            .isInstanceOf(DataIntegrityViolationException.class);

        // Explicit child-first deletion succeeds cleanly inside a transaction
        transactionTemplate.executeWithoutResult(status -> {
            assertThat(transactionRepository.existsByCategoryIdAndUserId(cat.getId(), user.getId())).isTrue();
            assertThat(budgetRepository.existsByCategoryIdAndUserId(cat.getId(), user.getId())).isTrue();

            budgetRepository.deleteByUserId(user.getId());
            transactionRepository.deleteByUserId(user.getId());
            categoryRepository.deleteByUserId(user.getId());
            userRepository.deleteById(user.getId());
        });

        createdUserIds.remove(user.getId());
        assertThat(userRepository.findById(user.getId())).isEmpty();
        assertThat(transactionRepository.findById(txn.getId())).isEmpty();
    }
}
