package com.spendwise.user.dto;

import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @NotBlank(message = "Full name is required.")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters.")
    String fullName,

    @NotNull(message = "Preferred currency is required.")
    CurrencyCode preferredCurrency,

    @NotNull(message = "Theme preference is required.")
    ThemePreference themePreference,

    @NotNull(message = "Budget alert threshold percentage is required.")
    @Min(value = 1, message = "Budget alert threshold must be between 1 and 100.")
    @Max(value = 100, message = "Budget alert threshold must be between 1 and 100.")
    Short budgetAlertThresholdPct
) {
    public UpdateProfileRequest {
        fullName = fullName == null ? null : fullName.trim();
    }
}
