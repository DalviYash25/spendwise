package com.spendwise.auth.dto;

import java.time.Instant;

import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;
import com.spendwise.user.User;

public record AuthUserResponse(
    Long id,
    String fullName,
    String email,
    CurrencyCode preferredCurrency,
    ThemePreference themePreference,
    short budgetAlertThresholdPct,
    boolean isDemo,
    Instant createdAt
) {
    public static AuthUserResponse from(User user) {
        return new AuthUserResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getPreferredCurrency(),
            user.getThemePreference(),
            user.getBudgetAlertThresholdPct(),
            user.isDemo(),
            user.getCreatedAt()
        );
    }
}
