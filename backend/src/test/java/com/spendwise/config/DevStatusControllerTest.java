package com.spendwise.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DevStatusController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("dev")
@TestPropertySource(properties = "spendwise.dev.status-endpoint.enabled=true")
class DevStatusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void devStatusEndpointReturnsUpWhenDevProfileAndFlagEnabled() throws Exception {
        mockMvc.perform(get("/api/dev/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("spendwise-backend"))
            .andExpect(jsonPath("$.databaseConfigured").value(false))
            .andExpect(jsonPath("$.devOnly").value(true));
    }
}
