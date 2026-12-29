package com.spendwise.budget.dto;

import java.util.List;

public record BudgetListResponse(
    int year,
    int month,
    int alertThresholdPct,
    String totalBudgetLimit,
    String totalSpent,
    String totalRemaining,
    String totalOverspent,
    List<BudgetItemResponse> items
) {
}
