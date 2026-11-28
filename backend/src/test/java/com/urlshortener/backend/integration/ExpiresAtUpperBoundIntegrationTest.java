package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class ExpiresAtUpperBoundIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Autowired
    UserService userService;

    @Test
    void create_shouldReturn400_whenExpiresAtIsBeyondUpperBound_andWithoutCustomAlias() throws Exception {
        String email = "expires-upper-bound-without-alias@example.com";
        User user = userService.register(new RegisterRequest(email, "password123"));
        String jwt = jwtTokenProvider.generateToken(email, user.getId());

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                      {"originalUrl":"https://example.com/far","expiresAt":"+300000-01-01T00:00:00Z"}
                                      """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("expiresAt"))
                .andExpect(jsonPath("$.errors[0].detail").value("expiresAt must be at most 1 year(s) from now"));
    }

    @Test
    void create_shouldReturn400_whenExpiresAtIsBeyondUpperBound_andWithCustomAlias() throws Exception {
        String email = "expires-upper-bound-with-alias@example.com";
        User user = userService.register(new RegisterRequest(email, "password123"));
        String jwt = jwtTokenProvider.generateToken(email, user.getId());

        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                     {"originalUrl":"https://example.com/far","customAlias":"far-future-alias","expiresAt":"+300000-01-01T00:00:00Z"}
                                     """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/problems/validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("expiresAt"))
                .andExpect(jsonPath("$.errors[0].detail").value("expiresAt must be at most 1 year(s) from now"));
    }
}
