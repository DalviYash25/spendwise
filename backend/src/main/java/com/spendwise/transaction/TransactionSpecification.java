package com.spendwise.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.spendwise.common.TransactionType;

import jakarta.persistence.criteria.Predicate;

/**
 * Composable parameterized JPA {@link Specification} for transaction filtering.
 * Always restricts results to the authenticated {@code userId}.
 */
public final class TransactionSpecification {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private TransactionSpecification() {
    }

    public static Specification<Transaction> matchingFilters(
        Long userId,
        String search,
        TransactionType type,
        Long categoryId,
        PaymentMethod paymentMethod,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal minAmount,
        BigDecimal maxAmount
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            // Mandatory tenant isolation predicate
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (paymentMethod != null) {
                predicates.add(cb.equal(root.get("paymentMethod"), paymentMethod));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLikeWildcards(search.trim().toLowerCase(Locale.ROOT)) + "%";
                Predicate titleMatch = cb.like(cb.lower(root.get("title")), pattern, LIKE_ESCAPE_CHAR);
                Predicate descriptionMatch = cb.like(cb.lower(root.get("description")), pattern, LIKE_ESCAPE_CHAR);
                predicates.add(cb.or(titleMatch, descriptionMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static String escapeLikeWildcards(String input) {
        return input
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }
}
