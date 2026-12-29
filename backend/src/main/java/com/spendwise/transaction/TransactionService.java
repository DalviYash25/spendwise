package com.spendwise.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.category.Category;
import com.spendwise.category.CategoryRepository;
import com.spendwise.common.MoneyUtils;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.BusinessRuleViolationException;
import com.spendwise.common.exception.ResourceNotFoundException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.dto.TransactionRequest;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

@Service
@ConditionalOnPersistence
public class TransactionService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_SEARCH_LENGTH = 100;
    public static final LocalDate MIN_TRANSACTION_DATE = LocalDate.of(2000, 1, 1);
    public static final LocalDate MAX_TRANSACTION_DATE = LocalDate.of(2100, 12, 31);

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "transactionDate",
        "amount",
        "createdAt",
        "title"
    );

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public TransactionService(
        TransactionRepository transactionRepository,
        CategoryRepository categoryRepository,
        UserRepository userRepository
    ) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<Transaction> listTransactions(
        Long userId,
        int page,
        int size,
        String sortParam,
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        String minAmountRaw,
        String maxAmountRaw
    ) {
        if (page < 0) {
            throw new BusinessRuleViolationException("Page index must be greater than or equal to 0.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessRuleViolationException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (search != null && search.length() > MAX_SEARCH_LENGTH) {
            throw new BusinessRuleViolationException("Search keyword must not exceed " + MAX_SEARCH_LENGTH + " characters.");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessRuleViolationException("startDate must be less than or equal to endDate.");
        }

        BigDecimal minAmount = minAmountRaw != null && !minAmountRaw.isBlank()
            ? MoneyUtils.parseStrictNonNegativeAmount(minAmountRaw.trim(), "minAmount")
            : null;
        BigDecimal maxAmount = maxAmountRaw != null && !maxAmountRaw.isBlank()
            ? MoneyUtils.parseStrictNonNegativeAmount(maxAmountRaw.trim(), "maxAmount")
            : null;
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BusinessRuleViolationException("minAmount must be less than or equal to maxAmount.");
        }

        Sort sort = parseAndValidateSort(sortParam);
        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<Transaction> spec = TransactionSpecification.matchingFilters(
            userId,
            search,
            type,
            categoryId,
            paymentMethod,
            startDate,
            endDate,
            minAmount,
            maxAmount
        );
        return transactionRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Transaction getTransaction(Long userId, Long transactionId) {
        return findOwnedTransaction(userId, transactionId);
    }

    @Transactional
    public Transaction createTransaction(Long userId, TransactionRequest request) {
        validateTransactionDate(request.transactionDate());
        Category category = findOwnedCategory(userId, request.categoryId());

        if (category.isArchived()) {
            throw new BusinessRuleViolationException("Cannot create a transaction using an archived category.");
        }
        if (category.getType() != request.type()) {
            throw new BusinessRuleViolationException("Transaction type must match the selected category type.");
        }

        User owner = userRepository.getReferenceById(userId);
        Transaction transaction = new Transaction(
            owner,
            category,
            request.type(),
            request.amount(),
            request.title(),
            request.transactionDate(),
            request.paymentMethod()
        );
        transaction.setDescription(request.description());

        return transactionRepository.saveAndFlush(transaction);
    }

    @Transactional
    public Transaction updateTransaction(Long userId, Long transactionId, TransactionRequest request) {
        validateTransactionDate(request.transactionDate());
        Transaction existing = findOwnedTransaction(userId, transactionId);
        Category category = findOwnedCategory(userId, request.categoryId());

        if (category.isArchived() && !category.getId().equals(existing.getCategory().getId())) {
            throw new BusinessRuleViolationException("Cannot move a transaction to an archived category.");
        }
        if (category.getType() != request.type()) {
            throw new BusinessRuleViolationException("Transaction type must match the selected category type.");
        }

        existing.setCategory(category);
        existing.setType(request.type());
        existing.setAmount(request.amount());
        existing.setTitle(request.title());
        existing.setDescription(request.description());
        existing.setTransactionDate(request.transactionDate());
        existing.setPaymentMethod(request.paymentMethod());

        return transactionRepository.saveAndFlush(existing);
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction existing = findOwnedTransaction(userId, transactionId);
        transactionRepository.delete(existing);
        transactionRepository.flush();
    }

    private Sort parseAndValidateSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(
                Sort.Order.desc("transactionDate"),
                Sort.Order.desc("id")
            );
        }
        String[] parts = sortParam.split(",", -1);
        if (parts.length > 2) {
            throw new BusinessRuleViolationException("Invalid sort parameter format.");
        }
        String field = parts[0].trim();
        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BusinessRuleViolationException("Unsupported sort field.");
        }

        Sort.Direction direction = Sort.Direction.DESC;
        if (parts.length == 2) {
            String dirRaw = parts[1].trim().toLowerCase(java.util.Locale.ROOT);
            if ("asc".equals(dirRaw)) {
                direction = Sort.Direction.ASC;
            } else if ("desc".equals(dirRaw)) {
                direction = Sort.Direction.DESC;
            } else {
                throw new BusinessRuleViolationException("Sort direction must be 'asc' or 'desc'.");
            }
        }

        // Deterministic secondary sort key prevents inconsistent paging on tied values.
        return Sort.by(
            new Sort.Order(direction, field),
            new Sort.Order(direction, "id")
        );
    }

    private void validateTransactionDate(LocalDate date) {
        if (date.isBefore(MIN_TRANSACTION_DATE) || date.isAfter(MAX_TRANSACTION_DATE)) {
            throw new BusinessRuleViolationException("Transaction date must be between 2000-01-01 and 2100-12-31.");
        }
    }

    private Transaction findOwnedTransaction(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndUserId(transactionId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Transaction was not found."));
    }

    private Category findOwnedCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category was not found."));
    }
}
