package com.spendwise.budget.dto;

import java.math.BigDecimal;

import com.spendwise.common.StrictMoneyDeserializer;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

public record UpdateBudgetRequest(
    @NotNull(message = "Budget limit is required.")
    @DecimalMin(value = "0.01", message = "Budget limit must be greater than or equal to 0.01.")
    @DecimalMax(value = "9999999999999.99", message = "Budget limit must not exceed 9999999999999.99.")
    @Digits(integer = 13, fraction = 2, message = "Budget limit must have at most 13 integer digits and 2 decimal places.")
    @JsonDeserialize(using = StrictMoneyDeserializer.class)
    BigDecimal amountLimit
) {
}
