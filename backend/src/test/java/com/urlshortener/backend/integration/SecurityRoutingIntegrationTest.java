package com.urlshortener.backend.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

// @AutoConfigureMockMvc 讓我們拿得到 MockMvc；
// ⚠️ 絕對不要加 (addFilters = false) —— filter chain 正是本檔唯一要驗的東西
@AutoConfigureMockMvc
public class SecurityRoutingIntegrationTest extends IntegrationTestBase {
    // IntegrationTestBase 提供 @SpringBootTest + Testcontainers（Postgres / Redis）

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired MockMvc mockMvc;
    @Autowired SpringDataUrlRepository urlRepo;
    @Autowired SpringDataUserRepository userRepo;

    private static final String EMAIL = "test@example.com";
    private static final String PASSWORD = "password";   // RegisterRequest 要求 8–72 字元

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        // 容器是 singleton、跨測試共用 → 每個測試前主動清空，否則 UNIQUE 約束會誤傷
        urlRepo.deleteAll();   // ⚠️ 順序：urls 有 user_id 外鍵，必須先刪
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
                .andReturn().getResponse().getContentAsString();

        token = JsonPath.read(body, "$.accessToken");
    }

    /**
     * API 面必須受保護。
     * 注意：UrlController 目前沒有任何 GET handler，這裡期望 401 而非 404 ——
     * 因為 SecurityFilterChain 跑在 DispatcherServlet 之前，請求還沒到路由就被攔下。
     * 換句話說，這個測試保護的是一條「還不存在的端點」（P3-03 的 stats）。
     */
    @Test
    void getApiUrls_shouldReturn401_whenNoJwt() throws Exception {
        mockMvc.perform(get("/api/urls/anything"))
                .andExpect(status().isUnauthorized())
                // RFC 7235 要求 401 必須帶這個 header；
                // 也順便釘住「我們覆寫了 Spring 預設的 Http403ForbiddenEntryPoint」
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    /**
     * 壞掉的 token 要走到 401，而不是變成 500。
     * （JwtTokenProvider.validateToken 把 JwtException 轉成 false，filter 因此不設 authentication）
     */
    @Test
    void getApiUrls_shouldReturn401_whenTokenIsGarbage() throws Exception {
        mockMvc.perform(get("/api/urls/anything")
                                .header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 公開面不需要 JWT。
     * 這條測試就是「redirect 被 anyRequest().authenticated() 吃掉」那個 bug 的守門員。
     */
    @Test
    void redirect_shouldReturn302_whenNoJwt() throws Exception {
        String body = createUrl("{\"originalUrl\": \"https://example.com\"}");
        String shortCode = JsonPath.read(body, "$.shortCode");

        mockMvc.perform(get("/" + shortCode))          // 故意不帶 Authorization
                .andExpect(status().isFound())          // 302（不是 301：保留未來統計點擊的可能）
                .andExpect(header().string("Location", "https://example.com"));
    }

    /**
     * 🔥 字母表守門員。
     * 這條跨越三個檔案：application.yaml（pattern）、SecurityConfig（permitAll matcher）、
     * RedirectController（@GetMapping）。任何一邊被改窄，含 - 或 _ 的 alias 就會回 401。
     */
    @ParameterizedTest   // ⚠️ 不能同時掛 @Test
    @ValueSource(strings = {"my-blog", "my_blog", "plainAlias"})
    void redirect_shouldReturn302_forAllAllowedAliasCharacters(String alias) throws Exception {
        createUrl("{\"originalUrl\": \"https://example.com\", \"customAlias\": \"" + alias + "\"}");
        // ⚠️ 欄位名是 customAlias，不是 alias。
        //    Jackson 預設安靜忽略不認識的欄位 → 打錯字不會報錯，只會讓 alias 沒被設定

        mockMvc.perform(get("/" + alias))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));
    }

    /** 建立短網址並回傳 response body（帶 JWT，共用） */
    private String createUrl(String json) throws Exception {
        return mockMvc.perform(post("/api/urls")
                                       .header("Authorization", "Bearer " + token)
                                       .contentType(MediaType.APPLICATION_JSON)
                                       .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }
}