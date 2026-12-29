package com.spendwise.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

import com.spendwise.common.exception.BusinessRuleViolationException;

/**
 * Exact monetary utilities for SpendWise ({@code DECIMAL(15,2)} / {@code BigDecimal}).
 * Never uses {@code float} or {@code double} and never silently truncates excess decimals.
 */
public final class MoneyUtils {

    public static final BigDecimal MIN_POSITIVE_AMOUNT = new BigDecimal("0.01");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");

    // Accepts unsigned decimal strings with 1..13 integer digits and optional 1..2 fractional digits.
    // Disallows leading zeros (except "0.xx"), signs, scientific notation, commas, and whitespace.
    private static final Pattern STRICT_DECIMAL_PATTERN = Pattern.compile("^(0|[1-9]\\d{0,12})(\\.\\d{1,2})?$");

    private MoneyUtils() {
    }

    /**
     * Parses a strictly positive monetary decimal string ({@code 0.01} to {@code 9999999999999.99}).
     * Rejects zero, negative values, > 2 decimal places, scientific notation, and malformed strings.
     */
    public static BigDecimal parseStrictPositiveAmount(String raw, String fieldName) {
        BigDecimal value = parseStrictNonNegativeAmount(raw, fieldName);
        if (value.compareTo(MIN_POSITIVE_AMOUNT) < 0) {
            throw new BusinessRuleViolationException(
                fieldName + " must be greater than or equal to 0.01."
            );
        }
        return value;
    }

    /**
     * Parses a non-negative monetary decimal string ({@code 0.00} to {@code 9999999999999.99}),
     * used for filter bounds such as {@code minAmount} and {@code maxAmount}.
     */
    public static BigDecimal parseStrictNonNegativeAmount(String raw, String fieldName) {
        if (raw == null || raw.isEmpty()) {
            throw new BusinessRuleViolationException(fieldName + " must be a valid decimal string.");
        }
        if (!STRICT_DECIMAL_PATTERN.matcher(raw).matches()) {
            throw new BusinessRuleViolationException(
                fieldName + " must be an unsigned decimal string with at most 13 integer digits and 2 decimal places."
            );
        }
        BigDecimal parsed = new BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY);
        if (parsed.compareTo(MAX_AMOUNT) > 0) {
            throw new BusinessRuleViolationException(
                fieldName + " must not exceed 9999999999999.99."
            );
        }
        return parsed;
    }

    /**
     * Returns whether a candidate string matches the strict unsigned decimal syntax
     * and represents a strictly positive value within {@code DECIMAL(15,2)} bounds.
     */
    public static boolean isValidPositiveAmount(String raw) {
        if (raw == null || !STRICT_DECIMAL_PATTERN.matcher(raw).matches()) {
            return false;
        }
        BigDecimal parsed = new BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY);
        return parsed.compareTo(MIN_POSITIVE_AMOUNT) >= 0 && parsed.compareTo(MAX_AMOUNT) <= 0;
    }

    /**
     * Formats a {@link BigDecimal} as a fixed two-decimal plain JSON string (e.g. {@code "1250.50"}).
     */
    public static String format(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
