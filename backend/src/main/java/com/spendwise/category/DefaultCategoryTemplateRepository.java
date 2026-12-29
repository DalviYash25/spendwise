package com.spendwise.category;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.spendwise.common.TransactionType;

public interface DefaultCategoryTemplateRepository extends JpaRepository<DefaultCategoryTemplate, Long> {

    List<DefaultCategoryTemplate> findByActiveTrueOrderByTypeAscSortOrderAscNameAsc();

    List<DefaultCategoryTemplate> findByActiveTrueAndTypeOrderBySortOrderAscNameAsc(TransactionType type);
}
