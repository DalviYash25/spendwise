package com.spendwise.user.dto;

import com.spendwise.common.validation.StrongPassword;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
    @NotBlank(message = "Current password is required.")
    @Size(max = 72, message = "Current password must not exceed 72 characters.")
    String currentPassword,

    @NotBlank(message = "New password is required.")
    @StrongPassword
    String newPassword,

    @NotBlank(message = "Password confirmation is required.")
    @Size(max = 72, message = "Password confirmation must not exceed 72 characters.")
    String confirmPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=[PROTECTED], newPassword=[PROTECTED], confirmPassword=[PROTECTED]]";
    }
}
