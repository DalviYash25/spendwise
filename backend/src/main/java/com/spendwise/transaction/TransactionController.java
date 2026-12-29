package com.spendwise.transaction;

import java.net.URI;
import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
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

import com.spendwise.common.PageResponse;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.UnauthorizedException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.security.CustomUserDetails;
import com.spendwise.transaction.dto.TransactionRequest;
import com.spendwise.transaction.dto.TransactionResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transactions")
@ConditionalOnPersistence
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<TransactionResponse>> listTransactions(
        @AuthenticationPrincipal CustomUserDetails principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "transactionDate,desc") String sort,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) TransactionType type,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) PaymentMethod paymentMethod,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @RequestParam(required = false) String minAmount,
        @RequestParam(required = false) String maxAmount
    ) {
        requirePrincipal(principal);
        Page<Transaction> result = transactionService.listTransactions(
            principal.getId(),
            page,
            size,
            sort,
            search,
            type,
            categoryId,
            paymentMethod,
            startDate,
            endDate,
            minAmount,
            maxAmount
        );
        return ResponseEntity.ok(PageResponse.from(result, TransactionResponse::from));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getTransaction(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        return ResponseEntity.ok(TransactionResponse.from(
            transactionService.getTransaction(principal.getId(), id)
        ));
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @RequestBody TransactionRequest request
    ) {
        requirePrincipal(principal);
        Transaction created = transactionService.createTransaction(principal.getId(), request);
        return ResponseEntity
            .created(URI.create("/api/v1/transactions/" + created.getId()))
            .body(TransactionResponse.from(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponse> updateTransaction(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id,
        @Valid @RequestBody TransactionRequest request
    ) {
        requirePrincipal(principal);
        Transaction updated = transactionService.updateTransaction(principal.getId(), id, request);
        return ResponseEntity.ok(TransactionResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
        @AuthenticationPrincipal CustomUserDetails principal,
        @PathVariable Long id
    ) {
        requirePrincipal(principal);
        transactionService.deleteTransaction(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    private void requirePrincipal(CustomUserDetails principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Authentication is required to access this resource.");
        }
    }
}
