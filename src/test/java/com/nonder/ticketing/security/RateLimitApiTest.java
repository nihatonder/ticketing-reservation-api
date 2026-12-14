package com.nonder.ticketing.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.rate-limit.requests-per-minute=2")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RateLimitApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testLoginReturns429AfterTooManyRequests() throws Exception {
        loginWithWrongPassword(HttpStatus.UNAUTHORIZED);
        loginWithWrongPassword(HttpStatus.UNAUTHORIZED);
        loginWithWrongPassword(HttpStatus.TOO_MANY_REQUESTS);
    }

    private void loginWithWrongPassword(HttpStatus expectedStatus) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "customer@ticketing.com", "password": "wrong-password"}
                                """))
                .andExpect(status().is(expectedStatus.value()));
    }
}