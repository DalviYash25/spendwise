package com.spendwise.report.dto;

import java.time.LocalDate;
import java.util.List;

import com.spendwise.analytics.dto.AnalyticsDtos.CategoryBreakdownItem;
import com.spendwise.analytics.dto.AnalyticsDtos.MonthlySummaryResponse;
import com.spendwise.budget.dto.BudgetItemResponse;
import com.spendwise.common.TransactionType;
import com.spendwise.transaction.PaymentMethod;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record AppliedTransactionFilters(
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        String minAmount,
        String maxAmount
    ) {
    }

    public record TransactionReportSummaryResponse(
        AppliedTransactionFilters filters,
        long recordCount,
        String totalIncome,
        String totalExpense,
        String netCashFlow
    ) {
    }

    public record PaymentMethodBreakdownItem(
        PaymentMethod paymentMethod,
        TransactionType type,
        String totalAmount,
        long transactionCount
    ) {
    }

    public record MonthlyReportResponse(
        int year,
        int month,
        MonthlySummaryResponse summary,
        List<CategoryBreakdownItem> expenseBreakdown,
        List<CategoryBreakdownItem> incomeBreakdown,
        List<PaymentMethodBreakdownItem> paymentMethodBreakdown,
        List<BudgetItemResponse> budgetVariance
    ) {
    }
}
