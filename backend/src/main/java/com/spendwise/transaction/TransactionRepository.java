package com.spendwise.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

import com.spendwise.common.TransactionType;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    interface TypeTotalProjection {
        TransactionType getType();
        BigDecimal getTotal();
        long getCount();
    }

    interface CategoryTotalProjection {
        Long getCategoryId();
        String getCategoryName();
        String getCategoryIcon();
        String getCategoryColorHex();
        boolean isCategoryArchived();
        BigDecimal getTotal();
        long getCount();
    }

    interface DailyTotalProjection {
        LocalDate getPeriodDate();
        BigDecimal getTotal();
        long getCount();
    }

    interface MonthlyTypeTotalProjection {
        int getYear();
        int getMonth();
        TransactionType getType();
        BigDecimal getTotal();
        long getCount();
    }

    interface PaymentMethodTotalProjection {
        PaymentMethod getPaymentMethod();
        TransactionType getType();
        BigDecimal getTotal();
        long getCount();
    }

    @Override
    @EntityGraph(attributePaths = "category")
    @NonNull
    Page<Transaction> findAll(@Nullable Specification<Transaction> spec, @NonNull Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<Transaction> findByUserIdOrderByTransactionDateDescIdDesc(Long userId, Pageable pageable);

    List<Transaction> findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
        Long userId,
        LocalDate startDate,
        LocalDate endDate
    );

    @EntityGraph(attributePaths = "category")
    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    boolean existsByCategoryIdAndUserId(Long categoryId, Long userId);

    void deleteByUserId(Long userId);

    @Query("""
        SELECT t.type AS type, COALESCE(SUM(t.amount), 0) AS total, COUNT(t) AS count
        FROM Transaction t
        WHERE t.user.id = :userId
        GROUP BY t.type
        """)
    List<TypeTotalProjection> sumByTypeForUser(@Param("userId") Long userId);

    @Query("""
        SELECT t.type AS type, COALESCE(SUM(t.amount), 0) AS total, COUNT(t) AS count
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        GROUP BY t.type
        """)
    List<TypeTotalProjection> sumByTypeForUserInRange(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.category.id = :categoryId
          AND t.type = :type
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        """)
    BigDecimal sumForUserCategoryTypeInRange(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("type") TransactionType type,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
        SELECT c.id AS categoryId,
               c.name AS categoryName,
               c.icon AS categoryIcon,
               c.colorHex AS categoryColorHex,
               c.archived AS categoryArchived,
               COALESCE(SUM(t.amount), 0) AS total,
               COUNT(t) AS count
        FROM Transaction t
        JOIN t.category c
        WHERE t.user.id = :userId
          AND t.type = :type
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        GROUP BY c.id, c.name, c.icon, c.colorHex, c.archived
        ORDER BY total DESC, c.id ASC
        """)
    List<CategoryTotalProjection> sumByCategoryForUserInRange(
        @Param("userId") Long userId,
        @Param("type") TransactionType type,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
        SELECT FUNCTION('YEAR', t.transactionDate) AS year,
               FUNCTION('MONTH', t.transactionDate) AS month,
               t.type AS type,
               COALESCE(SUM(t.amount), 0) AS total,
               COUNT(t) AS count
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        GROUP BY FUNCTION('YEAR', t.transactionDate), FUNCTION('MONTH', t.transactionDate), t.type
        ORDER BY year ASC, month ASC
        """)
    List<MonthlyTypeTotalProjection> sumByMonthAndTypeForUserInRange(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
        SELECT t.transactionDate AS periodDate,
               COALESCE(SUM(t.amount), 0) AS total,
               COUNT(t) AS count
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.type = :type
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        GROUP BY t.transactionDate
        ORDER BY t.transactionDate ASC
        """)
    List<DailyTotalProjection> sumDailyForUserInRange(
        @Param("userId") Long userId,
        @Param("type") TransactionType type,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    @Query("""
        SELECT t.paymentMethod AS paymentMethod,
               t.type AS type,
               COALESCE(SUM(t.amount), 0) AS total,
               COUNT(t) AS count
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.transactionDate >= :startDate
          AND t.transactionDate < :endDateExclusive
        GROUP BY t.paymentMethod, t.type
        ORDER BY t.paymentMethod ASC, t.type ASC
        """)
    List<PaymentMethodTotalProjection> sumByPaymentMethodForUserInRange(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDateExclusive") LocalDate endDateExclusive
    );

    long countByUserIdAndTransactionDateGreaterThanEqualAndTransactionDateLessThan(
        Long userId,
        LocalDate startDate,
        LocalDate endDateExclusive
    );
}
