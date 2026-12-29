package com.spendwise.auth.dto;

import com.spendwise.common.validation.StrongPassword;
import com.spendwise.user.User;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank(message = "Full name is required.")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters.")
    String fullName,

    @NotBlank(message = "Email is required.")
    @Email(message = "Please provide a valid email address.")
    @Size(max = 150, message = "Email must not exceed 150 characters.")
    String email,

    @NotBlank(message = "Password is required.")
    @StrongPassword
    String password
) {
    public RegisterRequest {
        fullName = fullName == null ? null : fullName.trim();
        email = User.normalizeEmail(email);
    }

    @Override
    public String toString() {
        return "RegisterRequest[fullName=<provided>, email=<provided>, password=[PROTECTED]]";
    }
}
