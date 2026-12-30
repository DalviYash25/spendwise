package com.spendwise.demo;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.spendwise.budget.Budget;
import com.spendwise.budget.BudgetRepository;
import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.category.DefaultCategoryInitializer;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.ForbiddenException;
import com.spendwise.common.exception.TooManyRequestsException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.security.InMemoryRateLimiter;
import com.spendwise.transaction.PaymentMethod;
import com.spendwise.transaction.Transaction;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;
import com.spendwise.user.UserRole;

/**
 * Manages temporary, isolated per-visitor synthetic demo accounts ({@code UDD-04}).
 * Never shares a single account across visitors and never modifies real user records.
 */
@Service
@ConditionalOnPersistence
public class DemoService {

    private static final Logger log = LoggerFactory.getLogger(DemoService.class);

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final DefaultCategoryInitializer defaultCategoryInitializer;
    private final PasswordEncoder passwordEncoder;
    private final InMemoryRateLimiter rateLimiter;
    private final SessionRegistry sessionRegistry;
    private final DemoProperties demoProperties;
    private final TransactionTemplate transactionTemplate;
    // Serializes capacity count-and-insert within a single JVM instance to prevent TOCTOU races.
    private final ReentrantLock demoCapacityLock = new ReentrantLock();

    public DemoService(
        UserRepository userRepository,
        CategoryRepository categoryRepository,
        TransactionRepository transactionRepository,
        BudgetRepository budgetRepository,
        DefaultCategoryInitializer defaultCategoryInitializer,
        PasswordEncoder passwordEncoder,
        InMemoryRateLimiter rateLimiter,
        SessionRegistry sessionRegistry,
        DemoProperties demoProperties,
        TransactionTemplate transactionTemplate
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.defaultCategoryInitializer = defaultCategoryInitializer;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.sessionRegistry = sessionRegistry;
        this.demoProperties = demoProperties;
        this.transactionTemplate = transactionTemplate;
    }

    public User createIsolatedDemoAccount(String clientIp) {
        if (!demoProperties.isEnabled()) {
            throw new ForbiddenException("Demo mode is currently disabled.");
        }

        String rateKey = "demo:" + (clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim());
        rateLimiter.checkAndConsume(
            rateKey,
            demoProperties.getRateLimit(),
            "Too many demo session requests. Please try again later."
        );

        String uniqueSuffix = UUID.randomUUID().toString().replace("-", "");
        String email = "demo-" + uniqueSuffix + "@demo.spendwise.local";
        // Cryptographically random 256-bit unexposed secret (43 URL-safe chars, within BCrypt's 72-byte limit).
        byte[] entropy = new byte[32];
        new SecureRandom().nextBytes(entropy);
        String randomSecret = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        String passwordHash = passwordEncoder.encode(randomSecret);

        // Lock around the entire transaction so the commit finishes before releasing,
        // guaranteeing strict enforcement of maxActiveAccounts under concurrent requests.
        demoCapacityLock.lock();
        try {
            return transactionTemplate.execute(status -> {
                Instant activeCutoff = Instant.now().minus(demoProperties.getTtlMinutes(), ChronoUnit.MINUTES);
                long activeDemos = userRepository.countByDemoTrueAndCreatedAtAfter(activeCutoff);
                if (activeDemos >= demoProperties.getMaxActiveAccounts()) {
                    throw new TooManyRequestsException(
                        "Maximum active demo accounts reached. Please try again shortly.",
                        60L
                    );
                }

                User demoUser = new User();
                demoUser.setFullName("Demo Visitor");
                demoUser.setEmail(email);
                demoUser.setPasswordHash(passwordHash);
                demoUser.setRole(UserRole.USER);
                demoUser.setPreferredCurrency(CurrencyCode.INR);
                demoUser.setThemePreference(ThemePreference.SYSTEM);
                demoUser.setBudgetAlertThresholdPct((short) 80);
                demoUser.setDemo(true);
                demoUser.setActive(true);

                User saved = userRepository.saveAndFlush(demoUser);
                seedSyntheticDataForUser(saved);
                return saved;
            });
        } finally {
            demoCapacityLock.unlock();
        }
    }

    @Transactional
    public DemoResetResponse resetDemoData(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ForbiddenException("Demo account is unavailable or expired."));
        if (!user.isDemo()) {
            throw new ForbiddenException("Demo reset is permitted for demo accounts only.");
        }

        // Strict child-first reset inside single transaction.
        budgetRepository.deleteByUserId(userId);
        transactionRepository.deleteByUserId(userId);
        categoryRepository.deleteByUserId(userId);
        categoryRepository.flush();

        int[] counts = seedSyntheticDataForUser(user);
        return new DemoResetResponse("Demo data reset successfully.", counts[0], counts[1]);
    }

    @Transactional(readOnly = true)
    public boolean isDemoAccountActive(Long userId) {
        var userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return false;
        }
        User user = userOpt.get();
        if (!user.isDemo()) {
            return true;
        }
        Instant expiresAt = user.getCreatedAt().plus(demoProperties.getTtlMinutes(), ChronoUnit.MINUTES);
        return Instant.now().isBefore(expiresAt);
    }

    /**
     * Deletes expired demo accounts ONLY (never real accounts) in safe
     * child-first order and expires any tracked in-memory sessions.
     */
    public int cleanupExpiredDemoAccounts() {
        Instant cutoff = Instant.now().minus(demoProperties.getTtlMinutes(), ChronoUnit.MINUTES);
        List<User> expired = userRepository.findByDemoTrueAndCreatedAtBefore(cutoff);
        int deletedCount = 0;

        for (User demoUser : expired) {
            if (!demoUser.isDemo()) {
                continue; // Extra defense-in-depth guard against real-account deletion.
            }
            try {
                expireSessionsForUser(demoUser);
                Boolean deleted = transactionTemplate.execute(status -> deleteDemoAccountWithinTx(demoUser.getId()));
                if (Boolean.TRUE.equals(deleted)) {
                    deletedCount++;
                }
            } catch (Exception ex) {
                log.warn("Failed to clean up expired demo user id={}", demoUser.getId(), ex);
            }
        }
        return deletedCount;
    }

    @Transactional
    public void deleteDemoAccountChildFirst(Long demoUserId) {
        deleteDemoAccountWithinTx(demoUserId);
    }

    private boolean deleteDemoAccountWithinTx(Long demoUserId) {
        User user = userRepository.findById(demoUserId).orElse(null);
        if (user == null || !user.isDemo()) {
            return false;
        }
        budgetRepository.deleteByUserId(demoUserId);
        transactionRepository.deleteByUserId(demoUserId);
        categoryRepository.deleteByUserId(demoUserId);
        userRepository.delete(user);
        userRepository.flush();
        return true;
    }

    private void expireSessionsForUser(User demoUser) {
        CustomUserDetails lookupKey = CustomUserDetails.sanitizedFrom(demoUser);
        List<SessionInformation> sessions = sessionRegistry.getAllSessions(lookupKey, false);
        for (SessionInformation info : sessions) {
            info.expireNow();
        }
    }

    private int[] seedSyntheticDataForUser(User user) {
        defaultCategoryInitializer.initializeDefaultCategoriesForUser(user);
        List<Category> cats = categoryRepository.findByUserIdOrderByTypeAscNameAsc(user.getId());
        Map<String, Category> byName = cats.stream()
            .collect(Collectors.toMap(Category::getName, c -> c));

        YearMonth currentYm = YearMonth.now();
        List<Transaction> transactions = new ArrayList<>();

        // 6 months of realistic synthetic INR income and expense records
        for (int offset = 5; offset >= 0; offset--) {
            YearMonth ym = currentYm.minusMonths(offset);
            int maxDay = Math.min(27, ym.lengthOfMonth());
            int dayFactor = 5 - offset;

            addTxn(transactions, user, byName.get("Salary"), TransactionType.INCOME,
                "55000.00", "Monthly Salary", "Synthetic payroll credit", ym.atDay(1), PaymentMethod.BANK_TRANSFER);
            if (offset % 2 == 0) {
                addTxn(transactions, user, byName.get("Freelance"), TransactionType.INCOME,
                    new BigDecimal("8500.00").add(BigDecimal.valueOf(dayFactor * 500L)).toPlainString(),
                    "UI Review Freelance", "Synthetic project fee", ym.atDay(Math.min(18, maxDay)), PaymentMethod.UPI);
            }
            addTxn(transactions, user, byName.get("Rent & Housing"), TransactionType.EXPENSE,
                "15000.00", "Apartment Rent", "Synthetic monthly rent", ym.atDay(3), PaymentMethod.BANK_TRANSFER);
            addTxn(transactions, user, byName.get("Groceries"), TransactionType.EXPENSE,
                new BigDecimal("3600.00").add(BigDecimal.valueOf(offset * 180L)).toPlainString(),
                "Monthly Groceries", "Synthetic supermarket bill", ym.atDay(6), PaymentMethod.UPI);
            addTxn(transactions, user, byName.get("Food & Dining"), TransactionType.EXPENSE,
                new BigDecimal("1850.50").add(BigDecimal.valueOf(dayFactor * 240L)).toPlainString(),
                "Cafe & Dining", "Synthetic dining expenses", ym.atDay(9), PaymentMethod.UPI);
            addTxn(transactions, user, byName.get("Food & Dining"), TransactionType.EXPENSE,
                "1420.00", "Weekend Takeout", "Synthetic meal order", ym.atDay(14), PaymentMethod.CREDIT_CARD);
            addTxn(transactions, user, byName.get("Transport"), TransactionType.EXPENSE,
                "1250.00", "Metro & Fuel", "Synthetic commute pass", ym.atDay(11), PaymentMethod.DEBIT_CARD);
            addTxn(transactions, user, byName.get("Utilities"), TransactionType.EXPENSE,
                new BigDecimal("2100.00").add(BigDecimal.valueOf(offset * 95L)).toPlainString(),
                "Electricity & Broadband", "Synthetic utility bills", ym.atDay(15), PaymentMethod.UPI);
            addTxn(transactions, user, byName.get("Entertainment"), TransactionType.EXPENSE,
                "899.00", "Streaming & Cinema", "Synthetic subscription", ym.atDay(19), PaymentMethod.CREDIT_CARD);
            if (offset % 2 == 1) {
                addTxn(transactions, user, byName.get("Shopping"), TransactionType.EXPENSE,
                    "2499.00", "Apparel & Essentials", "Synthetic retail spend", ym.atDay(22), PaymentMethod.CREDIT_CARD);
            }
            if (offset == 0 || offset == 3) {
                addTxn(transactions, user, byName.get("Healthcare"), TransactionType.EXPENSE,
                    "750.00", "Pharmacy Visit", "Synthetic medical bill", ym.atDay(Math.min(20, maxDay)), PaymentMethod.CASH);
            }
            if (offset == 0 || offset == 2 || offset == 4) {
                addTxn(transactions, user, byName.get("Education"), TransactionType.EXPENSE,
                    "1999.00", "Online Course", "Synthetic learning resource", ym.atDay(Math.min(24, maxDay)), PaymentMethod.UPI);
            }
        }
        transactionRepository.saveAll(transactions);

        // 6 current-month budgets covering ON_TRACK, WARNING, and EXCEEDED states naturally
        List<Budget> budgets = List.of(
            new Budget(user, byName.get("Rent & Housing"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("15000.00")),
            new Budget(user, byName.get("Food & Dining"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("4000.00")),
            new Budget(user, byName.get("Groceries"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("5000.00")),
            new Budget(user, byName.get("Transport"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("2000.00")),
            new Budget(user, byName.get("Utilities"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("2500.00")),
            new Budget(user, byName.get("Entertainment"), currentYm.getYear(), (short) currentYm.getMonthValue(), new BigDecimal("1500.00"))
        );
        budgetRepository.saveAll(budgets);
        budgetRepository.flush();

        return new int[] { transactions.size(), budgets.size() };
    }

    private void addTxn(
        List<Transaction> list,
        User user,
        Category category,
        TransactionType type,
        String amount,
        String title,
        String description,
        LocalDate date,
        PaymentMethod method
    ) {
        Transaction t = new Transaction(user, category, type, new BigDecimal(amount), title, date, method);
        t.setDescription(description);
        list.add(t);
    }
}
