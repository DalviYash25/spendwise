package com.spendwise.category;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.spendwise.security.ConditionalOnPersistence;
import com.spendwise.user.User;

/**
 * Clones all active rows from {@code default_category_templates} into
 * user-owned {@code categories} during account registration.
 * Runs with {@link Propagation#MANDATORY} so user creation and default
 * category cloning always succeed or roll back atomically together.
 */
@Service
@ConditionalOnPersistence
public class DefaultCategoryInitializer {

    private final DefaultCategoryTemplateRepository templateRepository;
    private final CategoryRepository categoryRepository;

    public DefaultCategoryInitializer(
        DefaultCategoryTemplateRepository templateRepository,
        CategoryRepository categoryRepository
    ) {
        this.templateRepository = templateRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int initializeDefaultCategoriesForUser(User user) {
        List<DefaultCategoryTemplate> templates = templateRepository
            .findByActiveTrueOrderByTypeAscSortOrderAscNameAsc();
        List<Category> userCategories = templates.stream()
            .map(template -> new Category(
                user,
                template.getName(),
                template.getType(),
                template.getIcon(),
                template.getColorHex(),
                true
            ))
            .toList();
        categoryRepository.saveAll(userCategories);
        categoryRepository.flush();
        return userCategories.size();
    }
}
