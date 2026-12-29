package com.spendwise.user.dto;

import java.time.Instant;

import com.spendwise.user.CurrencyCode;
import com.spendwise.user.ThemePreference;
import com.spendwise.user.User;
import com.spendwise.user.UserRole;

public record ProfileResponse(
    Long id,
    String fullName,
    String email,
    UserRole role,
    CurrencyCode preferredCurrency,
    ThemePreference themePreference,
    short budgetAlertThresholdPct,
    boolean isDemo,
    Instant createdAt,
    Instant updatedAt
) {
    public static ProfileResponse from(User user) {
        return new ProfileResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            user.getPreferredCurrency(),
            user.getThemePreference(),
            user.getBudgetAlertThresholdPct(),
            user.isDemo(),
            user.getCreatedAt(),
            user.getUpdatedAt()
        );
    }
}
