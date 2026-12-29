package com.spendwise.transaction.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.spendwise.category.Category;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.transaction.PaymentMethod;
import com.spendwise.transaction.Transaction;

public record TransactionResponse(
    Long id,
    Long categoryId,
    String categoryName,
    String categoryIcon,
    String categoryColorHex,
    TransactionType type,
    String amount,
    String title,
    String description,
    LocalDate transactionDate,
    PaymentMethod paymentMethod,
    Instant createdAt,
    Instant updatedAt
) {
    public static TransactionResponse from(Transaction transaction) {
        Category category = transaction.getCategory();
        return new TransactionResponse(
            transaction.getId(),
            category.getId(),
            category.getName(),
            category.getIcon(),
            category.getColorHex(),
            transaction.getType(),
            MoneyUtils.format(transaction.getAmount()),
            transaction.getTitle(),
            transaction.getDescription(),
            transaction.getTransactionDate(),
            transaction.getPaymentMethod(),
            transaction.getCreatedAt(),
            transaction.getUpdatedAt()
        );
    }
}
