package com.spendwise.budget;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact {@link BigDecimal} financial calculations for budgets and percentages.
 */
public final class BudgetCalculationUtils {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_TWO_DP = new BigDecimal("0.00");

    private BudgetCalculationUtils() {
    }

    public static BigDecimal remaining(BigDecimal limit, BigDecimal spent) {
        return limit.subtract(spent).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal overspent(BigDecimal limit, BigDecimal spent) {
        BigDecimal diff = spent.subtract(limit);
        return diff.compareTo(BigDecimal.ZERO) > 0
            ? diff.setScale(2, RoundingMode.HALF_UP)
            : ZERO_TWO_DP;
    }

    public static BigDecimal utilizationPercent(BigDecimal limit, BigDecimal spent) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return spent.multiply(HUNDRED).divide(limit, 2, RoundingMode.HALF_UP);
    }

    /**
     * Determines budget status using exact {@link BigDecimal} monetary comparisons
     * so rounded display percentages (e.g. 100.00% for ₹10,000.01 / ₹10,000.00,
     * or 80.00% for ₹7,999.99 / ₹10,000.00 at 80%) never misclassify a budget.
     */
    public static BudgetStatus status(BigDecimal limit, BigDecimal spent, int alertThresholdPct) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0 || spent == null) {
            return BudgetStatus.ON_TRACK;
        }
        if (spent.compareTo(limit) > 0) {
            return BudgetStatus.EXCEEDED;
        }
        BigDecimal scaledSpent = spent.multiply(HUNDRED);
        BigDecimal thresholdAmount = limit.multiply(BigDecimal.valueOf(alertThresholdPct));
        if (scaledSpent.compareTo(thresholdAmount) >= 0) {
            return BudgetStatus.WARNING;
        }
        return BudgetStatus.ON_TRACK;
    }

    public static BudgetStatus status(BigDecimal utilizationPercent, int alertThresholdPct) {
        if (utilizationPercent == null) {
            return BudgetStatus.ON_TRACK;
        }
        if (utilizationPercent.compareTo(HUNDRED) > 0) {
            return BudgetStatus.EXCEEDED;
        }
        if (utilizationPercent.compareTo(BigDecimal.valueOf(alertThresholdPct)) >= 0) {
            return BudgetStatus.WARNING;
        }
        return BudgetStatus.ON_TRACK;
    }
}
