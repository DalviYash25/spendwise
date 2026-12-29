package com.spendwise.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.budget.BudgetCalculationUtils;
import com.spendwise.budget.BudgetService;
import com.spendwise.budget.BudgetStatus;
import com.spendwise.budget.dto.BudgetItemResponse;
import com.spendwise.budget.dto.BudgetListResponse;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.dashboard.dto.DashboardSummaryResponse;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.AllTimeTotals;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.BudgetAlertItem;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.BudgetSummary;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.CategoryShareItem;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.MonthlySummary;
import com.spendwise.dashboard.dto.DashboardSummaryResponse.SelectedPeriod;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.transaction.TransactionRepository.CategoryTotalProjection;
import com.spendwise.transaction.TransactionRepository.TypeTotalProjection;
import com.spendwise.transaction.dto.TransactionResponse;

@Service
@ConditionalOnPersistence
public class DashboardService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int MAX_RECENT_LIMIT = 20;

    private final TransactionRepository transactionRepository;
    private final BudgetService budgetService;

    public DashboardService(TransactionRepository transactionRepository, BudgetService budgetService) {
        this.transactionRepository = transactionRepository;
        this.budgetService = budgetService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long userId, int year, int month, int recentLimit) {
        BudgetService.validatePeriod(year, month);
        if (recentLimit < 1 || recentLimit > MAX_RECENT_LIMIT) {
            throw new BusinessRuleViolationException("recentLimit must be between 1 and " + MAX_RECENT_LIMIT + ".");
        }

        // 1. All-time cumulative totals (strictly distinct from selected-month net savings).
        BigDecimal allIncome = BigDecimal.ZERO;
        BigDecimal allExpense = BigDecimal.ZERO;
        long allCount = 0L;
        for (TypeTotalProjection row : transactionRepository.sumByTypeForUser(userId)) {
            if (row.getType() == TransactionType.INCOME) {
                allIncome = allIncome.add(row.getTotal());
            } else if (row.getType() == TransactionType.EXPENSE) {
                allExpense = allExpense.add(row.getTotal());
            }
            allCount += row.getCount();
        }
        AllTimeTotals allTime = new AllTimeTotals(
            MoneyUtils.format(allIncome),
            MoneyUtils.format(allExpense),
            MoneyUtils.format(allIncome.subtract(allExpense)),
            allCount
        );

        // 2. Selected-month totals using half-open [firstDayOfMonth, firstDayOfNextMonth).
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate endExclusive = ym.plusMonths(1).atDay(1);

        BigDecimal monthIncome = BigDecimal.ZERO;
        BigDecimal monthExpense = BigDecimal.ZERO;
        long monthCount = 0L;
        for (TypeTotalProjection row : transactionRepository.sumByTypeForUserInRange(userId, start, endExclusive)) {
            if (row.getType() == TransactionType.INCOME) {
                monthIncome = monthIncome.add(row.getTotal());
            } else if (row.getType() == TransactionType.EXPENSE) {
                monthExpense = monthExpense.add(row.getTotal());
            }
            monthCount += row.getCount();
        }
        BigDecimal netSavings = monthIncome.subtract(monthExpense);
        String savingsRate = monthIncome.compareTo(BigDecimal.ZERO) > 0
            ? netSavings.multiply(HUNDRED).divide(monthIncome, 2, RoundingMode.HALF_UP).toPlainString()
            : null;
        MonthlySummary monthlySummary = new MonthlySummary(
            MoneyUtils.format(monthIncome),
            MoneyUtils.format(monthExpense),
            MoneyUtils.format(netSavings),
            savingsRate,
            monthCount
        );

        // 3. Selected-month expense breakdown by category (includes archived historical categories).
        List<CategoryTotalProjection> catRows = transactionRepository.sumByCategoryForUserInRange(
            userId, TransactionType.EXPENSE, start, endExclusive
        );
        List<CategoryShareItem> breakdown = new ArrayList<>(catRows.size());
        for (CategoryTotalProjection row : catRows) {
            String share = monthExpense.compareTo(BigDecimal.ZERO) > 0
                ? row.getTotal().multiply(HUNDRED).divide(monthExpense, 2, RoundingMode.HALF_UP).toPlainString()
                : "0.00";
            breakdown.add(new CategoryShareItem(
                row.getCategoryId(),
                row.getCategoryName(),
                row.getCategoryColorHex(),
                row.isCategoryArchived(),
                MoneyUtils.format(row.getTotal()),
                share
            ));
        }

        // 4. Selected-month budget summary & active alerts (WARNING / EXCEEDED).
        BudgetListResponse budgets = budgetService.listBudgets(userId, year, month);
        int warningCount = 0;
        int exceededCount = 0;
        List<BudgetAlertItem> alerts = new ArrayList<>();
        for (BudgetItemResponse item : budgets.items()) {
            if (item.status() == BudgetStatus.WARNING) {
                warningCount++;
                alerts.add(new BudgetAlertItem(
                    item.id(), item.categoryId(), item.categoryName(),
                    item.utilizationPercent(), item.overspentAmount(), item.status()
                ));
            } else if (item.status() == BudgetStatus.EXCEEDED) {
                exceededCount++;
                alerts.add(new BudgetAlertItem(
                    item.id(), item.categoryId(), item.categoryName(),
                    item.utilizationPercent(), item.overspentAmount(), item.status()
                ));
            }
        }
        BigDecimal totalLimit = new BigDecimal(budgets.totalBudgetLimit());
        BigDecimal totalSpent = new BigDecimal(budgets.totalSpent());
        BigDecimal overallUtil = BudgetCalculationUtils.utilizationPercent(totalLimit, totalSpent);
        BudgetSummary budgetSummary = new BudgetSummary(
            budgets.totalBudgetLimit(),
            budgets.totalSpent(),
            budgets.totalRemaining(),
            budgets.totalOverspent(),
            overallUtil != null ? MoneyUtils.format(overallUtil) : null,
            budgets.items().size(),
            warningCount,
            exceededCount
        );

        // 5. Most recent transactions (all-time, reverse chronological).
        List<TransactionResponse> recent = transactionRepository
            .findByUserIdOrderByTransactionDateDescIdDesc(userId, PageRequest.of(0, recentLimit))
            .getContent()
            .stream()
            .map(TransactionResponse::from)
            .toList();

        return new DashboardSummaryResponse(
            new SelectedPeriod(year, month),
            allTime,
            monthlySummary,
            breakdown,
            budgetSummary,
            alerts,
            recent
        );
    }
}
