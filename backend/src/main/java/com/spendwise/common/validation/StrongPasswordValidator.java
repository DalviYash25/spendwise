package com.spendwise.common.validation;

import java.util.regex.Pattern;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validates PRD password complexity rules:
 * 8 to 72 characters (BCrypt safe max bytes), >= 1 uppercase, >= 1 lowercase,
 * >= 1 digit, and >= 1 special (non-alphanumeric, non-whitespace) character.
 */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 72;
    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9\\s]");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // Let @NotBlank handle null/empty checks cleanly
        }
        int length = value.length();
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            return false;
        }
        // Guard against multi-byte UTF-8 inputs exceeding BCrypt's 72-byte limit
        if (value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_LENGTH) {
            return false;
        }
        return UPPER.matcher(value).find()
            && LOWER.matcher(value).find()
            && DIGIT.matcher(value).find()
            && SPECIAL.matcher(value).find();
    }
}
