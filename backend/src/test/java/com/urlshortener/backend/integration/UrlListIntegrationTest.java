package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
public class UrlListIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UrlService urlService;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    // 真的 token 經過 JwtAuthenticationFilter：Principal 的值錯了，A 就會看到 B 的連結
    @Test
    void listUrls_shouldReturnOnlyTheRequestersLinks() throws Exception {
        String aliceToken = registerAndIssueToken("list-alice@example.com");
        String bobToken = registerAndIssueToken("list-bob@example.com");
        createLink("list-bob@example.com");
        String aliceCode = createLink("list-alice@example.com"); // 夾在 Bob 的兩條中間
        createLink("list-bob@example.com");

        mockMvc.perform(get("/api/urls").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].shortCode").value(aliceCode));
        mockMvc.perform(get("/api/urls").header("Authorization", "Bearer " + bobToken))
                .andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void listUrls_shouldSplit21LinksIntoPagesNewestFirst() throws Exception {
        String email = "list-pages@example.com";
        String token = registerAndIssueToken(email);
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            codes.add(createLink(email));
        }

        mockMvc.perform(get("/api/urls").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(20))
                .andExpect(jsonPath("$.items[0].shortCode").value(codes.get(20))) // 最新的在最前
                .andExpect(jsonPath("$.items[19].shortCode").value(codes.get(1)))
                .andExpect(jsonPath("$.total").value(21))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/urls").param("page", "1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].shortCode").value(codes.get(0)));
        mockMvc.perform(get("/api/urls").param("page", "2").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()) // 超過最後一頁：200＋空陣列
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(21));
    }

    // filter 層的規則：GET /api/urls 必須登入
    @Test
    void listUrls_shouldReturn401_whenNoToken() throws Exception {
        mockMvc.perform(get("/api/urls"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    private String registerAndIssueToken(String email) {
        User user = userService.register(new RegisterRequest(email, "password"));
        return jwtTokenProvider.generateToken(email, user.getId());
    }

    private String createLink(String email) {
        return urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();
    }
}
