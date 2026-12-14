package com.nonder.ticketing.auth;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthApiTest {

    private static final String NEW_USER = """
            {"email": "new@ticketing.com", "password": "Password123"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testUserCanRegisterLoginAndRefresh() throws Exception {
        send("/api/auth/register", NEW_USER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new@ticketing.com"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String tokens = send("/api/auth/login", NEW_USER)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        refresh(JsonPath.read(tokens, "$.refreshToken"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());
        refresh(JsonPath.read(tokens, "$.accessToken")).andExpect(status().isUnauthorized());
    }

    @Test
    void testInvalidRequestReturns400WithTheFieldErrors() throws Exception {
        send("/api/auth/register", """
                {"email": "not-an-email", "password": "short"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void testUsedEmailReturns409() throws Exception {
        send("/api/auth/register", NEW_USER).andExpect(status().isCreated());
        send("/api/auth/register", NEW_USER).andExpect(status().isConflict());
    }

    private ResultActions refresh(String token) throws Exception {
        return send("/api/auth/refresh", """
                {"refreshToken": "%s"}
                """.formatted(token));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}