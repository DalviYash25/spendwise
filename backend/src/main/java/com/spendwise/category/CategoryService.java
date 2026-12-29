package com.spendwise.category;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.budget.BudgetRepository;
import com.spendwise.category.dto.ArchiveCategoryRequest;
import com.spendwise.category.dto.CreateCategoryRequest;
import com.spendwise.category.dto.UpdateCategoryRequest;
import com.spendwise.common.TransactionType;
import com.spendwise.common.exception.ConflictException;
import com.spendwise.common.exception.ResourceNotFoundException;
import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.transaction.TransactionRepository;
import com.spendwise.user.User;
import com.spendwise.user.UserRepository;

@Service
@ConditionalOnPersistence
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final UserRepository userRepository;

    public CategoryService(
        CategoryRepository categoryRepository,
        TransactionRepository transactionRepository,
        BudgetRepository budgetRepository,
        UserRepository userRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Category> listCategories(Long userId, TransactionType type, boolean includeArchived) {
        if (type != null) {
            return includeArchived
                ? categoryRepository.findByUserIdAndTypeOrderByNameAsc(userId, type)
                : categoryRepository.findByUserIdAndTypeAndArchivedFalseOrderByNameAsc(userId, type);
        }
        return includeArchived
            ? categoryRepository.findByUserIdOrderByTypeAscNameAsc(userId)
            : categoryRepository.findByUserIdAndArchivedFalseOrderByTypeAscNameAsc(userId);
    }

    @Transactional(readOnly = true)
    public Category getCategory(Long userId, Long categoryId) {
        return findOwnedCategory(userId, categoryId);
    }

    @Transactional
    public Category createCategory(Long userId, CreateCategoryRequest request) {
        if (categoryRepository.existsByUserIdAndTypeAndNameIgnoreCase(userId, request.type(), request.name())) {
            throw new ConflictException("A category with this name and type already exists.");
        }

        User owner = userRepository.getReferenceById(userId);
        Category category = new Category(
            owner,
            request.name(),
            request.type(),
            request.icon(),
            request.colorHex(),
            false
        );

        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A category with this name and type already exists.");
        }
    }

    @Transactional
    public Category updateCategory(Long userId, Long categoryId, UpdateCategoryRequest request) {
        Category category = findOwnedCategory(userId, categoryId);

        if (categoryRepository.existsByUserIdAndTypeAndNameIgnoreCaseAndIdNot(
            userId,
            category.getType(),
            request.name(),
            category.getId()
        )) {
            throw new ConflictException("A category with this name and type already exists.");
        }

        category.setName(request.name());
        category.setIcon(request.icon());
        category.setColorHex(request.colorHex());

        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A category with this name and type already exists.");
        }
    }

    @Transactional
    public Category setArchived(Long userId, Long categoryId, ArchiveCategoryRequest request) {
        Category category = findOwnedCategory(userId, categoryId);
        category.setArchived(Boolean.TRUE.equals(request.archived()));
        return categoryRepository.saveAndFlush(category);
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = findOwnedCategory(userId, categoryId);

        if (category.isDefaultCategory()) {
            throw new ConflictException("Default categories cannot be deleted. Archive this category instead.");
        }

        boolean hasTransactions = transactionRepository.existsByCategoryIdAndUserId(categoryId, userId);
        boolean hasBudgets = budgetRepository.existsByCategoryIdAndUserId(categoryId, userId);
        if (hasTransactions || hasBudgets) {
            throw new ConflictException(
                "Category is referenced by existing transactions or budgets and cannot be deleted. Archive it instead."
            );
        }

        categoryRepository.delete(category);
        categoryRepository.flush();
    }

    private Category findOwnedCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category was not found."));
    }
}
