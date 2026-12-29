package com.spendwise.category;

import java.net.URI;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.category.dto.ArchiveCategoryRequest;
import com.spendwise.category.dto.CategoryResponse;
import com.spendwise.category.dto.CreateCategoryRequest;
import com.spendwise.category.dto.UpdateCategoryRequest;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/categories")
@ConditionalOnPersistence
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> listCategories(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) TransactionType type,
        @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        requirePrincipal(principal);
        List<CategoryResponse> items = categoryService
            .listCategories(principal.getId(), type, includeArchived)
            .stream()
            .map(CategoryResponse::from)
            .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> getCategory(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(CategoryResponse.from(categoryService.getCategory(principal.getId(), id)));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @RequestBody CreateCategoryRequest request
    ) {
        requirePrincipal(principal);
        Category created;
        try {
            created = categoryService.createCategory(principal.getId(), request);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A category with this name and type already exists.");
        }
        return ResponseEntity
            .created(URI.create("/api/v1/categories/" + created.getId()))
            .body(CategoryResponse.from(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> updateCategory(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateCategoryRequest request
    ) {
        requirePrincipal(principal);
        Category updated;
        try {
            updated = categoryService.updateCategory(principal.getId(), id, request);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A category with this name and type already exists.");
        }
        return ResponseEntity.ok(CategoryResponse.from(updated));
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<CategoryResponse> archiveCategory(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id,
        @Valid @RequestBody ArchiveCategoryRequest request
    ) {
        requirePrincipal(principal);
        Category updated = categoryService.setArchived(principal.getId(), id, request);
        return ResponseEntity.ok(CategoryResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        try {
            categoryService.deleteCategory(principal.getId(), id);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(
                "Category is referenced by existing transactions or budgets and cannot be deleted. Archive it instead."
            );
        }
        return ResponseEntity.noContent().build();
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
