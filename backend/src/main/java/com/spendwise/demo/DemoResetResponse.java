package com.spendwise.demo;

public record DemoResetResponse(
    String message,
    int seededTransactions,
    int seededBudgets
) {
}
