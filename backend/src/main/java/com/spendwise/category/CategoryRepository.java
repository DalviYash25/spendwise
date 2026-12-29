package com.spendwise.category;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.spendwise.common.TransactionType;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByUserIdOrderByTypeAscNameAsc(Long userId);

    List<Category> findByUserIdAndArchivedFalseOrderByTypeAscNameAsc(Long userId);

    List<Category> findByUserIdAndTypeOrderByNameAsc(Long userId, TransactionType type);

    List<Category> findByUserIdAndTypeAndArchivedFalseOrderByNameAsc(Long userId, TransactionType type);

    Optional<Category> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndTypeAndNameIgnoreCase(Long userId, TransactionType type, String name);

    boolean existsByUserIdAndTypeAndNameIgnoreCaseAndIdNot(
        Long userId,
        TransactionType type,
        String name,
        Long excludedId
    );

    void deleteByUserId(Long userId);
}
