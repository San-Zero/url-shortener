package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class MissingAccountIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    @Autowired
    UserService userService;

    @Autowired
    UrlService urlService;

    private String ghostToken() {
        return jwtTokenProvider.generateToken("ghost@example.com", 999_999L);
    }

    @Test
    void create_shouldReturn401_whenAccountIsGone() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + ghostToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                        {"originalUrl":"https://example.com"}
                                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.detail").value("Missing, invalid, or expired access token."));
    }

    @Test
    void deactivate_shouldReturn401_whenAccountIsGone() throws Exception {
        String email = "missing-account-delete@example.com";
        userService.register(new RegisterRequest(email, "password123"));
        CreateUrlResponse created =
                urlService.generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email);

        String shortCode = created.getShortCode();

        mockMvc.perform(delete("/api/urls/" + shortCode).header("Authorization", "Bearer " + ghostToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.detail").value("Missing, invalid, or expired access token."));
    }

    @Test
    void stats_shouldReturn401_whenAccountIsGone() throws Exception {
        String email = "missing-account-stats@example.com";
        userService.register(new RegisterRequest(email, "password123"));
        CreateUrlResponse created =
                urlService.generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email);

        String shortCode = created.getShortCode();

        mockMvc.perform(get("/api/urls/" + shortCode + "/stats").header("Authorization", "Bearer " + ghostToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.detail").value("Missing, invalid, or expired access token."));
    }
}
