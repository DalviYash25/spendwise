package com.spendwise.budget;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdAndBudgetYearAndBudgetMonthOrderByIdAsc(
        Long userId,
        int budgetYear,
        short budgetMonth
    );

    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    Optional<Budget> findByUserIdAndCategoryIdAndBudgetYearAndBudgetMonth(
        Long userId,
        Long categoryId,
        int budgetYear,
        short budgetMonth
    );

    boolean existsByCategoryIdAndUserId(Long categoryId, Long userId);

    void deleteByUserId(Long userId);
}
