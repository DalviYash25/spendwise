package com.spendwise.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Updates mutable category fields only. {@code type} is immutable once created
 * to preserve historical transaction and composite foreign key integrity.
 */
public record UpdateCategoryRequest(
    @NotBlank(message = "Category name is required.")
    @Size(min = 2, max = 60, message = "Category name must be between 2 and 60 characters.")
    String name,

    @NotBlank(message = "Category icon is required.")
    @Size(max = 40, message = "Category icon must not exceed 40 characters.")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "Category icon may only contain lowercase letters, digits, and hyphens.")
    String icon,

    @NotBlank(message = "Category color is required.")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Category color must be a valid hex code (#RRGGBB).")
    String colorHex
) {
    public UpdateCategoryRequest {
        name = CreateCategoryRequest.normalizeName(name);
        icon = icon == null ? null : icon.trim().toLowerCase(java.util.Locale.ROOT);
        colorHex = colorHex == null ? null : colorHex.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
