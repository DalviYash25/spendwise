package com.spendwise.budget;

import java.net.URI;
import java.time.YearMonth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.spendwise.budget.dto.BudgetItemResponse;
import com.spendwise.budget.dto.BudgetListResponse;
import com.spendwise.budget.dto.BudgetRequest;
import com.spendwise.budget.dto.CopyBudgetsRequest;
import com.spendwise.budget.dto.CopyBudgetsResponse;
import com.spendwise.budget.dto.UpdateBudgetRequest;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/budgets")
@ConditionalOnPersistence
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<BudgetListResponse> listBudgets(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(required = false) Integer year,
        @RequestParam(required = false) Integer month
    ) {
        requirePrincipal(principal);
        YearMonth now = YearMonth.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(budgetService.listBudgets(principal.getId(), targetYear, targetMonth));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BudgetItemResponse> getBudget(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(budgetService.getBudget(principal.getId(), id));
    }

    @PostMapping
    public ResponseEntity<BudgetItemResponse> createBudget(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @RequestBody BudgetRequest request
    ) {
        requirePrincipal(principal);
        BudgetItemResponse created;
        try {
            created = budgetService.createBudget(principal.getId(), request);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A budget already exists for this category and period.");
        }
        return ResponseEntity
            .created(URI.create("/api/v1/budgets/" + created.id()))
            .body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<BudgetItemResponse> updateBudget(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id,
        @Valid @RequestBody UpdateBudgetRequest request
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(budgetService.updateBudget(principal.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBudget(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        budgetService.deleteBudget(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/copy")
    public ResponseEntity<CopyBudgetsResponse> copyBudgets(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @RequestBody CopyBudgetsRequest request
    ) {
        requirePrincipal(principal);
        CopyBudgetsResponse response;
        try {
            response = budgetService.copyBudgets(principal.getId(), request);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Budget copy conflicted with existing target-period budgets.");
        }
        return ResponseEntity.ok(response);
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
