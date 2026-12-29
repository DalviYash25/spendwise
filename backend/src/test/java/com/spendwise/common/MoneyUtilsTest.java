package com.spendwise.common;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.spendwise.common.exception.BusinessRuleViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyUtilsTest {

    @ParameterizedTest
    @ValueSource(strings = { "0.01", "1", "12.5", "1250.50", "9999999999999.99" })
    void parsesValidPositiveAmountsWithExactScaleTwo(String raw) {
        BigDecimal parsed = MoneyUtils.parseStrictPositiveAmount(raw, "amount");
        assertThat(parsed.scale()).isEqualTo(2);
        assertThat(parsed).isPositive();
        assertThat(MoneyUtils.isValidPositiveAmount(raw)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        " ",
        "0",
        "0.0",
        "0.00",
        "-0.01",
        "-100.00",
        "+100.00",
        "10.123",
        "10.000",
        "10000000000000.00",
        "01.50",
        "1,250.00",
        "1e3",
        "abc",
        "100.00 ",
        ".50",
        "50."
    })
    void rejectsInvalidPositiveAmounts(String raw) {
        assertThat(MoneyUtils.isValidPositiveAmount(raw)).isFalse();
        assertThatThrownBy(() -> MoneyUtils.parseStrictPositiveAmount(raw, "amount"))
            .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void formatsFixedTwoDecimalPlainStrings() {
        assertThat(MoneyUtils.format(new BigDecimal("100"))).isEqualTo("100.00");
        assertThat(MoneyUtils.format(new BigDecimal("1250.5"))).isEqualTo("1250.50");
        assertThat(MoneyUtils.format(new BigDecimal("0.01"))).isEqualTo("0.01");
        assertThat(MoneyUtils.format(new BigDecimal("9999999999999.99"))).isEqualTo("9999999999999.99");
        assertThat(MoneyUtils.format(null)).isNull();
    }
}
