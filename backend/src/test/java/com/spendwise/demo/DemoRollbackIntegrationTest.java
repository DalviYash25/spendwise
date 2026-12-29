package com.spendwise.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.spendwise.transaction.TransactionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class DemoRollbackIntegrationTest {

    @Autowired
    private DemoService demoService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private TransactionRepository transactionRepository;

    @Test
    void rollsBackDemoUserAndCategoriesWhenSeedingFails() {
        Integer beforeUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE is_demo = 1", Integer.class);
        Integer beforeCats = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Integer.class);

        doThrow(new IllegalStateException("Simulated demo seed failure"))
            .when(transactionRepository)
            .saveAll(anyIterable());

        assertThatThrownBy(() -> demoService.createIsolatedDemoAccount("127.0.0.1"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Simulated demo seed failure");

        Integer afterUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE is_demo = 1", Integer.class);
        Integer afterCats = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Integer.class);
        assertThat(afterUsers).isEqualTo(beforeUsers);
        assertThat(afterCats).isEqualTo(beforeCats);
    }
}
