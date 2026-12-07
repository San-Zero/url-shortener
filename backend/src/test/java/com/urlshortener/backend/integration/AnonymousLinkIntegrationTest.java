package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@TestPropertySource(properties = "app.anonymous-links.enabled=true")
public class AnonymousLinkIntegrationTest extends IntegrationTestBase {

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Autowired
    SpringDataUrlRepository urlRepo;

    @Autowired
    SpringDataUserRepository userRepo;

    private static final String EMAIL = "test@example.com";
    private static final String PASSWORD = "password"; // RegisterRequest 要求至少 8 字元、至多 72 UTF-8 bytes
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        // 容器是 singleton、跨測試共用 → 每個測試前主動清空，否則 UNIQUE 約束會誤傷
        urlRepo.deleteAll(); // ⚠️ 順序：urls 有 user_id 外鍵，必須先刪
        userRepo.deleteAll();

        // 走真實的註冊流程（而不是直接塞資料庫）→ 順便驗證這條路徑沒壞
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());

        // 走真實的登入流程取得 JWT
        // ⚠️ 失敗歸因：因為這裡依賴登入，登入本身必須另有測試，
        //    否則登入壞掉時這裡的紅燈會誤導你去查 redirect
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        token = JsonPath.read(body, "$.accessToken");
    }

    @Test
    void create_shouldReturn201WithExpiresAt_whenNoAuthorizationHeader() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer abc", "Bearer ", "Basic abc"})
    void create_shouldReturn401_whenAuthorizationHeaderIsNotAValidToken(String authorization) throws Exception {
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_shouldReturn401LoginRequiredAndSaveNothing_whenAnonymousSendsAlias() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\", \"customAlias\":\"my-alias\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.type").value("/problems/login-required"))
                .andExpect(jsonPath("$.title").value("Login Required"));

        assertThat(urlRepo.count()).isZero();
    }

    @Test
    void create_shouldReturn201_whenAuthTokenIsValid() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void deactivate_shouldReturn401_whenNoAuthorizationHeader() throws Exception {
        String alias = "test";
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\", \"customAlias\": \"" + alias + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/urls/" + alias)).andExpect(status().isUnauthorized());
    }

    @Test
    void deactivate_shouldReturn403_whenLoggedInUserTargetsAnonymousLink() throws Exception {
        String code = createAnonymously();

        mockMvc.perform(delete("/api/urls/" + code).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUrlStats_shouldReturn401_whenNoAuthorizationHeader() throws Exception {
        String alias = "test";
        mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\", \"customAlias\": \"" + alias + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/urls/" + alias + "/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void getUrlStats_shouldReturn403_whenLoggedInUserTargetsAnonymousLink() throws Exception {
        String code = createAnonymously();

        mockMvc.perform(get("/api/urls/" + code + "/stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    private String createAnonymously() throws Exception {
        String body = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/a\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.shortCode");
    }
}
