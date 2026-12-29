package com.spendwise.dashboard.dto;

import java.util.List;

import com.spendwise.budget.BudgetStatus;
import com.spendwise.transaction.dto.TransactionResponse;

public record DashboardSummaryResponse(
    SelectedPeriod selectedPeriod,
    AllTimeTotals allTime,
    MonthlySummary monthlySummary,
    List<CategoryShareItem> categoryBreakdown,
    BudgetSummary budgetSummary,
    List<BudgetAlertItem> budgetAlerts,
    List<TransactionResponse> recentTransactions
) {
    public record SelectedPeriod(int year, int month) {
    }

    public record AllTimeTotals(
        String totalIncome,
        String totalExpense,
        String availableBalance,
        long transactionCount
    ) {
    }

    public record MonthlySummary(
        String income,
        String expense,
        String netSavings,
        String savingsRatePercent,
        long transactionCount
    ) {
    }

    public record CategoryShareItem(
        Long categoryId,
        String categoryName,
        String categoryColorHex,
        boolean categoryArchived,
        String amount,
        String sharePercent
    ) {
    }

    public record BudgetSummary(
        String totalBudgetLimit,
        String totalSpent,
        String totalRemaining,
        String totalOverspent,
        String overallUtilizationPercent,
        int budgetCount,
        int warningCount,
        int exceededCount
    ) {
    }

    public record BudgetAlertItem(
        Long budgetId,
        Long categoryId,
        String categoryName,
        String utilizationPercent,
        String overspentAmount,
        BudgetStatus status
    ) {
    }
}
