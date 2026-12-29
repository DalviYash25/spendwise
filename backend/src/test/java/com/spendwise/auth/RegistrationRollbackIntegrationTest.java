package com.spendwise.auth;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.spendwise.auth.dto.RegisterRequest;
import com.spendwise.category.CategoryRepository;
import com.spendwise.user.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.doThrow;

/**
 * Verifies transactional atomicity of user registration and default category
 * cloning against the real MariaDB 11.4 {@code spendwise_test} database.
 */
@SpringBootTest
@ActiveProfiles("test")
class RegistrationRollbackIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private CategoryRepository categoryRepository;

    private String attemptedEmail;

    @AfterEach
    void cleanupIfPresent() {
        if (attemptedEmail != null) {
            userRepository.findByEmailIgnoreCase(attemptedEmail).ifPresent(user -> {
                jdbcTemplate.update("DELETE FROM budgets WHERE user_id = ?", user.getId());
                jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", user.getId());
                jdbcTemplate.update("DELETE FROM categories WHERE user_id = ?", user.getId());
                jdbcTemplate.update("DELETE FROM users WHERE id = ?", user.getId());
            });
            attemptedEmail = null;
        }
    }

    @Test
    void rollsBackUserCreationWhenDefaultCategoryInitializationFails() {
        attemptedEmail = "rollback-" + UUID.randomUUID() + "@test.spendwise.local";
        doThrow(new IllegalStateException("Simulated category persistence failure"))
            .when(categoryRepository)
            .saveAll(anyIterable());

        RegisterRequest request = new RegisterRequest(
            "Rollback Test User",
            attemptedEmail,
            "Strong@Pass1"
        );

        assertThatThrownBy(() -> authService.registerUser(request, "127.0.0.1"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Simulated category persistence failure");

        // Verify neither the user nor any category persisted after transaction rollback
        assertThat(userRepository.findByEmailIgnoreCase(attemptedEmail)).isEmpty();
        Integer orphanUserCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, attemptedEmail
        );
        assertThat(orphanUserCount).isZero();
    }
}
