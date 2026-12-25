package com.spendwise.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = "spendwise.dev.status-endpoint.enabled=true")
class DevStatusControllerDisabledWithoutDevProfileTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void devStatusEndpointIsUnavailableWithoutDevProfileEvenIfFlagTrue() throws Exception {
        assertThat(context.getBeansOfType(DevStatusController.class)).isEmpty();
        mockMvc.perform(get("/api/dev/status"))
            .andExpect(status().isNotFound());
    }
}
