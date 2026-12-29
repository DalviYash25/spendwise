package com.spendwise.budget.dto;

import com.spendwise.budget.BudgetStatus;

public record BudgetItemResponse(
    Long id,
    Long categoryId,
    String categoryName,
    String categoryIcon,
    String categoryColorHex,
    boolean categoryArchived,
    int budgetYear,
    int budgetMonth,
    String amountLimit,
    String spentAmount,
    String remainingAmount,
    String overspentAmount,
    String utilizationPercent,
    BudgetStatus status
) {
}
