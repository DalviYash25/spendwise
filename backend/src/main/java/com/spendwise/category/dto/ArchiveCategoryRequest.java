package com.spendwise.category.dto;

import jakarta.validation.constraints.NotNull;

public record ArchiveCategoryRequest(
    @NotNull(message = "Archived flag is required.")
    Boolean archived
) {
}
