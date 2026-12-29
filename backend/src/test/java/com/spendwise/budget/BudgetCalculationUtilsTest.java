package com.spendwise.budget;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetCalculationUtilsTest {

    @Test
    void evaluatesBoundaryThresholdsAndOverspendingExactly() {
        BigDecimal limit = new BigDecimal("1000.00");

        // 79.99% -> ON_TRACK
        BigDecimal u1 = BudgetCalculationUtils.utilizationPercent(limit, new BigDecimal("799.90"));
        assertThat(u1).isEqualByComparingTo("79.99");
        assertThat(BudgetCalculationUtils.status(u1, 80)).isEqualTo(BudgetStatus.ON_TRACK);
        assertThat(BudgetCalculationUtils.remaining(limit, new BigDecimal("799.90"))).isEqualByComparingTo("200.10");
        assertThat(BudgetCalculationUtils.overspent(limit, new BigDecimal("799.90"))).isEqualByComparingTo("0.00");

        // 80.00% -> WARNING
        BigDecimal u2 = BudgetCalculationUtils.utilizationPercent(limit, new BigDecimal("800.00"));
        assertThat(u2).isEqualByComparingTo("80.00");
        assertThat(BudgetCalculationUtils.status(u2, 80)).isEqualTo(BudgetStatus.WARNING);

        // 100.00% -> WARNING
        BigDecimal u3 = BudgetCalculationUtils.utilizationPercent(limit, new BigDecimal("1000.00"));
        assertThat(u3).isEqualByComparingTo("100.00");
        assertThat(BudgetCalculationUtils.status(u3, 80)).isEqualTo(BudgetStatus.WARNING);
        assertThat(BudgetCalculationUtils.remaining(limit, new BigDecimal("1000.00"))).isEqualByComparingTo("0.00");
        assertThat(BudgetCalculationUtils.overspent(limit, new BigDecimal("1000.00"))).isEqualByComparingTo("0.00");

        // 100.01% -> EXCEEDED with negative remaining and exact overspent
        BigDecimal u4 = BudgetCalculationUtils.utilizationPercent(limit, new BigDecimal("1000.10"));
        assertThat(u4).isEqualByComparingTo("100.01");
        assertThat(BudgetCalculationUtils.status(u4, 80)).isEqualTo(BudgetStatus.EXCEEDED);
        assertThat(BudgetCalculationUtils.remaining(limit, new BigDecimal("1000.10"))).isEqualByComparingTo("-0.10");
        assertThat(BudgetCalculationUtils.overspent(limit, new BigDecimal("1000.10"))).isEqualByComparingTo("0.10");

        // Zero limit handled safely
        assertThat(BudgetCalculationUtils.utilizationPercent(BigDecimal.ZERO, new BigDecimal("10.00"))).isNull();
    }
}
