package com.spendwise.common.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class StrongPasswordValidatorTest {

    private final StrongPasswordValidator validator = new StrongPasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = {
        "Strong@Pass1",
        "Ab1!efgh",
        "SpendWise#2026!",
        "Valid$Password99"
    })
    void acceptsStrongPasswords(String candidate) {
        assertThat(validator.isValid(candidate, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "Short1!",
        "alllowercase1!",
        "ALLUPPERCASE1!",
        "NoDigitsHere!",
        "NoSpecialChar123",
        "NoSpecial WithSpace1",
        "   !A1a"
    })
    void rejectsWeakPasswords(String candidate) {
        assertThat(validator.isValid(candidate, null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // 73 ASCII chars (exceeds BCrypt 72-byte limit)
        "Aa1!aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    })
    void rejectsPasswordsOver72Bytes(String candidate) {
        assertThat(candidate.length()).isGreaterThan(72);
        assertThat(validator.isValid(candidate, null)).isFalse();
    }
}
