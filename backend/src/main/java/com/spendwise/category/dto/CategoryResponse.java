package com.spendwise.category.dto;

import java.time.Instant;

import com.spendwise.category.Category;
import com.spendwise.common.TransactionType;

public record CategoryResponse(
    Long id,
    String name,
    TransactionType type,
    String icon,
    String colorHex,
    boolean isDefault,
    boolean isArchived,
    Instant createdAt,
    Instant updatedAt
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
            category.getId(),
            category.getName(),
            category.getType(),
            category.getIcon(),
            category.getColorHex(),
            category.isDefaultCategory(),
            category.isArchived(),
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }
}
