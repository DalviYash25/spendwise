package com.spendwise.budget.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CopyBudgetsRequest(
    @NotNull(message = "Source year is required.")
    @Min(value = 2000, message = "Source year must be between 2000 and 2100.")
    @Max(value = 2100, message = "Source year must be between 2000 and 2100.")
    Integer sourceYear,

    @NotNull(message = "Source month is required.")
    @Min(value = 1, message = "Source month must be between 1 and 12.")
    @Max(value = 12, message = "Source month must be between 1 and 12.")
    Short sourceMonth,

    @NotNull(message = "Target year is required.")
    @Min(value = 2000, message = "Target year must be between 2000 and 2100.")
    @Max(value = 2100, message = "Target year must be between 2000 and 2100.")
    Integer targetYear,

    @NotNull(message = "Target month is required.")
    @Min(value = 1, message = "Target month must be between 1 and 12.")
    @Max(value = 12, message = "Target month must be between 1 and 12.")
    Short targetMonth,

    Boolean overwriteExisting
) {
    public boolean shouldOverwrite() {
        return Boolean.TRUE.equals(overwriteExisting);
    }
}
