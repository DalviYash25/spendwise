package com.spendwise.analytics.dto;

import java.time.LocalDate;
import java.util.List;

import com.spendwise.common.TransactionType;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record IncomeVsExpenseResponse(List<MonthlyCashFlowPoint> series) {
    }

    public record MonthlyCashFlowPoint(
        int year,
        int month,
        String label,
        String income,
        String expense,
        String net
    ) {
    }

    public record CategoryBreakdownResponse(
        TransactionType type,
        LocalDate startDate,
        LocalDate endDate,
        String totalAmount,
        List<CategoryBreakdownItem> categories
    ) {
    }

    public record CategoryBreakdownItem(
        Long categoryId,
        String categoryName,
        String categoryIcon,
        String categoryColorHex,
        boolean categoryArchived,
        String amount,
        String sharePercent,
        long transactionCount
    ) {
    }

    public record SpendingTrendsResponse(
        String granularity,
        TransactionType type,
        LocalDate startDate,
        LocalDate endDate,
        List<TrendPoint> points
    ) {
    }

    public record TrendPoint(
        String period,
        String amount,
        long transactionCount
    ) {
    }

    public record MonthlySummaryResponse(
        int year,
        int month,
        String income,
        String expense,
        String netSavings,
        String savingsRatePercent,
        String averageDailyExpense,
        long transactionCount,
        CategoryBreakdownItem topExpenseCategory
    ) {
    }

    public record PeriodCompareResponse(
        PeriodTotals currentPeriod,
        PeriodTotals previousPeriod,
        PeriodDelta delta
    ) {
    }

    public record PeriodTotals(
        LocalDate startDate,
        LocalDate endDate,
        String income,
        String expense,
        String net
    ) {
    }

    public record PeriodDelta(
        String incomeAmount,
        String incomePercent,
        String expenseAmount,
        String expensePercent,
        String netAmount,
        String netPercent
    ) {
    }
}
