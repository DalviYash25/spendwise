package com.spendwise.budget;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.budget.dto.BudgetItemResponse;
import com.spendwise.budget.dto.BudgetListResponse;
import com.spendwise.budget.dto.BudgetRequest;
import com.spendwise.budget.dto.CopyBudgetsRequest;
import com.spendwise.budget.dto.CopyBudgetsResponse;
import com.spendwise.budget.dto.UpdateBudgetRequest;
import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.ResourceNotFoundException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.transaction.TransactionRepository.CategoryTotalProjection;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

@Service
@ConditionalOnPersistence
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public BudgetService(
        BudgetRepository budgetRepository,
        CategoryRepository categoryRepository,
        TransactionRepository transactionRepository,
        UserRepository userRepository
    ) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public BudgetListResponse listBudgets(Long userId, int year, int month) {
        validatePeriod(year, month);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));
        int thresholdPct = user.getBudgetAlertThresholdPct();

        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate endExclusive = ym.plusMonths(1).atDay(1);

        List<Budget> budgets = budgetRepository.findByUserIdAndBudgetYearAndBudgetMonthOrderByIdAsc(
            userId, year, (short) month
        );

        // Single aggregate query computes actual spending per category for this month.
        Map<Long, BigDecimal> spentByCategory = new HashMap<>();
        if (!budgets.isEmpty()) {
            List<CategoryTotalProjection> totals = transactionRepository.sumByCategoryForUserInRange(
                userId, TransactionType.EXPENSE, start, endExclusive
            );
            for (CategoryTotalProjection row : totals) {
                spentByCategory.put(row.getCategoryId(), row.getTotal());
            }
        }

        BigDecimal totalLimit = BigDecimal.ZERO;
        BigDecimal totalSpent = BigDecimal.ZERO;
        List<BudgetItemResponse> items = new ArrayList<>(budgets.size());

        for (Budget budget : budgets) {
            BigDecimal spent = spentByCategory.getOrDefault(budget.getCategory().getId(), BigDecimal.ZERO);
            BudgetItemResponse item = toEnrichedResponse(budget, spent, thresholdPct);
            items.add(item);
            totalLimit = totalLimit.add(budget.getAmountLimit());
            totalSpent = totalSpent.add(spent);
        }

        return new BudgetListResponse(
            year,
            month,
            thresholdPct,
            MoneyUtils.format(totalLimit),
            MoneyUtils.format(totalSpent),
            MoneyUtils.format(BudgetCalculationUtils.remaining(totalLimit, totalSpent)),
            MoneyUtils.format(BudgetCalculationUtils.overspent(totalLimit, totalSpent)),
            items
        );
    }

    @Transactional(readOnly = true)
    public BudgetItemResponse getBudget(Long userId, Long budgetId) {
        Budget budget = findOwnedBudget(userId, budgetId);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));
        return enrichSingleBudget(budget, userId, user.getBudgetAlertThresholdPct());
    }

    @Transactional
    public BudgetItemResponse createBudget(Long userId, BudgetRequest request) {
        validatePeriod(request.budgetYear(), request.budgetMonth());
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));
        Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category was not found."));

        if (category.getType() != TransactionType.EXPENSE) {
            throw new BusinessRuleViolationException("Budgets can only be created for EXPENSE categories.");
        }
        if (category.isArchived()) {
            throw new BusinessRuleViolationException("Cannot create a budget for an archived category.");
        }
        if (budgetRepository.existsByUserIdAndCategoryIdAndBudgetYearAndBudgetMonth(
            userId, category.getId(), request.budgetYear(), request.budgetMonth()
        )) {
            throw new ConflictException("A budget already exists for this category and period.");
        }

        Budget budget = new Budget(
            user, category, request.budgetYear(), request.budgetMonth(), request.amountLimit()
        );
        Budget saved;
        try {
            saved = budgetRepository.saveAndFlush(budget);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A budget already exists for this category and period.");
        }

        return enrichSingleBudget(saved, userId, user.getBudgetAlertThresholdPct());
    }

    @Transactional
    public BudgetItemResponse updateBudget(Long userId, Long budgetId, UpdateBudgetRequest request) {
        Budget budget = findOwnedBudget(userId, budgetId);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));

        budget.setAmountLimit(request.amountLimit());
        Budget saved = budgetRepository.saveAndFlush(budget);
        return enrichSingleBudget(saved, userId, user.getBudgetAlertThresholdPct());
    }

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        Budget budget = findOwnedBudget(userId, budgetId);
        budgetRepository.delete(budget);
        budgetRepository.flush();
    }

    @Transactional
    public CopyBudgetsResponse copyBudgets(Long userId, CopyBudgetsRequest request) {
        validatePeriod(request.sourceYear(), request.sourceMonth());
        validatePeriod(request.targetYear(), request.targetMonth());

        if (request.sourceYear().equals(request.targetYear())
            && request.sourceMonth().equals(request.targetMonth())) {
            throw new BusinessRuleViolationException("Source and target budget periods must be different.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account was not found."));

        List<Budget> sourceBudgets = budgetRepository.findByUserIdAndBudgetYearAndBudgetMonthOrderByIdAsc(
            userId, request.sourceYear(), request.sourceMonth()
        );

        int copied = 0;
        int skipped = 0;
        boolean overwrite = request.shouldOverwrite();

        for (Budget src : sourceBudgets) {
            Category category = src.getCategory();
            if (category.isArchived() || category.getType() != TransactionType.EXPENSE) {
                skipped++;
                continue;
            }
            var existingOpt = budgetRepository.findByUserIdAndCategoryIdAndBudgetYearAndBudgetMonth(
                userId, category.getId(), request.targetYear(), request.targetMonth()
            );
            if (existingOpt.isPresent()) {
                if (overwrite) {
                    Budget target = existingOpt.get();
                    target.setAmountLimit(src.getAmountLimit());
                    budgetRepository.save(target);
                    copied++;
                } else {
                    skipped++;
                }
            } else {
                budgetRepository.save(new Budget(
                    user, category, request.targetYear(), request.targetMonth(), src.getAmountLimit()
                ));
                copied++;
            }
        }
        budgetRepository.flush();
        return new CopyBudgetsResponse(copied, skipped);
    }

    public static void validatePeriod(int year, int month) {
        if (year < 2000 || year > 2100) {
            throw new BusinessRuleViolationException("Year must be between 2000 and 2100.");
        }
        if (month < 1 || month > 12) {
            throw new BusinessRuleViolationException("Month must be between 1 and 12.");
        }
    }

    private BudgetItemResponse enrichSingleBudget(Budget budget, Long userId, int thresholdPct) {
        YearMonth ym = YearMonth.of(budget.getBudgetYear(), budget.getBudgetMonth());
        BigDecimal spent = transactionRepository.sumForUserCategoryTypeInRange(
            userId,
            budget.getCategory().getId(),
            TransactionType.EXPENSE,
            ym.atDay(1),
            ym.plusMonths(1).atDay(1)
        );
        return toEnrichedResponse(budget, spent != null ? spent : BigDecimal.ZERO, thresholdPct);
    }

    private BudgetItemResponse toEnrichedResponse(Budget budget, BigDecimal spent, int thresholdPct) {
        Category category = budget.getCategory();
        BigDecimal limit = budget.getAmountLimit();
        BigDecimal remaining = BudgetCalculationUtils.remaining(limit, spent);
        BigDecimal overspent = BudgetCalculationUtils.overspent(limit, spent);
        BigDecimal utilization = BudgetCalculationUtils.utilizationPercent(limit, spent);
        BudgetStatus status = BudgetCalculationUtils.status(limit, spent, thresholdPct);

        return new BudgetItemResponse(
            budget.getId(),
            category.getId(),
            category.getName(),
            category.getIcon(),
            category.getColorHex(),
            category.isArchived(),
            budget.getBudgetYear(),
            budget.getBudgetMonth(),
            MoneyUtils.format(limit),
            MoneyUtils.format(spent),
            MoneyUtils.format(remaining),
            MoneyUtils.format(overspent),
            MoneyUtils.format(utilization),
            status
        );
    }

    private Budget findOwnedBudget(Long userId, Long budgetId) {
        return budgetRepository.findByIdAndUserId(budgetId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Budget was not found."));
    }
}
