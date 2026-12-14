package com.nonder.ticketing.security;

import com.nonder.ticketing.auth.AuthService;
import com.nonder.ticketing.auth.dto.LoginRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MonitoringSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/v3/api-docs", "/v3/api-docs.yaml", "/swagger-ui/index.html"})
    void testHealthAndApiDocsArePublic(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isOk());
    }

    @Test
    void testOnlyAdminsCanSeeMetrics() throws Exception {
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, login("customer@ticketing.com")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, login("admin@ticketing.com")))
                .andExpect(status().isOk());
    }

    private String login(String email) {
        return "Bearer " + authService.login(new LoginRequest(email, "Password123")).accessToken();
    }
}