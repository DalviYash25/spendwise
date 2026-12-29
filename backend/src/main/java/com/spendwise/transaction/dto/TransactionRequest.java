package com.spendwise.transaction.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.spendwise.common.StrictMoneyDeserializer;
import com.spendwise.common.TransactionType;
import com.spendwise.transaction.PaymentMethod;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record TransactionRequest(
    @NotNull(message = "Category is required.")
    Long categoryId,

    @NotNull(message = "Transaction type is required.")
    TransactionType type,

    @NotNull(message = "Amount is required.")
    @DecimalMin(value = "0.01", message = "Amount must be greater than or equal to 0.01.")
    @DecimalMax(value = "9999999999999.99", message = "Amount must not exceed 9999999999999.99.")
    @Digits(integer = 13, fraction = 2, message = "Amount must have at most 13 integer digits and 2 decimal places.")
    @JsonDeserialize(using = StrictMoneyDeserializer.class)
    BigDecimal amount,

    @NotBlank(message = "Title is required.")
    @Size(min = 1, max = 120, message = "Title must be between 1 and 120 characters.")
    String title,

    @Size(max = 500, message = "Description must not exceed 500 characters.")
    String description,

    @NotNull(message = "Transaction date is required.")
    LocalDate transactionDate,

    @NotNull(message = "Payment method is required.")
    PaymentMethod paymentMethod
) {
    public TransactionRequest {
        title = title == null ? null : title.trim();
        if (description != null) {
            String trimmed = description.trim();
            description = trimmed.isEmpty() ? null : trimmed;
        }
    }
}
