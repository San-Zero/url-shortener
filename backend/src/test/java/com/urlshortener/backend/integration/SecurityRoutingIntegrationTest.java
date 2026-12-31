package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.web.servlet.MockMvc;

// @AutoConfigureMockMvc 讓我們拿得到 MockMvc；
// ⚠️ 絕對不要加 (addFilters = false) —— filter chain 正是本檔唯一要驗的東西
@AutoConfigureMockMvc
public class SecurityRoutingIntegrationTest extends IntegrationTestBase {
    // IntegrationTestBase 提供 @SpringBootTest + Testcontainers（Postgres / Redis）

    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired
    MockMvc mockMvc;

    @Autowired
    SpringDataUrlRepository urlRepo;

    @Autowired
    SpringDataUserRepository userRepo;

    private static final String EMAIL = "test@example.com";
    private static final String PASSWORD = "correct-horse-battery"; // RegisterRequest 要求至少 15 字元、至多 72 UTF-8 bytes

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
                        .header("X-CSRF-Protection", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        token = JsonPath.read(body, "$.accessToken");
    }

    /**
     * API 面必須受保護。
     * 注意：/api/urls/anything 沒有對應的 handler，這裡期望 401 而非 404
     * 因為 SecurityFilterChain 跑在 DispatcherServlet 之前，請求還沒到路由就被攔下；
     * 沒登入的人因此探測不到哪些路徑存在。存在的端點（GET /api/urls）由 UrlListIntegrationTest 守。
     */
    @Test
    void getApiUrls_shouldReturn401_whenNoJwt() throws Exception {
        mockMvc.perform(get("/api/urls/anything"))
                .andExpect(status().isUnauthorized())
                // RFC 7235 要求 401 必須帶這個 header；
                // 也順便釘住「我們覆寫了 Spring 預設的 Http403ForbiddenEntryPoint」
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.instance").value("/api/urls/anything"));
    }

    /**
     * 壞掉的 token 要走到 401，而不是變成 500。
     * （JwtTokenProvider.validateToken 把 JwtException 轉成 false，filter 因此不設 authentication）
     */
    @Test
    void getApiUrls_shouldReturn401_whenTokenIsGarbage() throws Exception {
        mockMvc.perform(get("/api/urls/anything").header("Authorization", "Bearer not-a-real-token"))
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

        mockMvc.perform(get("/" + shortCode)) // 故意不帶 Authorization
                .andExpect(status().isFound()) // 302（不是 301：保留未來統計點擊的可能）
                .andExpect(header().string("Location", "https://example.com"));
    }

    /**
     * 🔥 字母表守門員。
     * 這條跨越三個檔案：application.yaml（pattern）、SecurityConfig（permitAll matcher）、
     * RedirectController（@GetMapping）。任何一邊被改窄，含 - 或 _ 的 alias 就會回 401。
     */
    @ParameterizedTest // ⚠️ 不能同時掛 @Test
    @ValueSource(strings = {"my-blog", "my_blog", "plainAlias"})
    void redirect_shouldReturn302_forAllAllowedAliasCharacters(String alias) throws Exception {
        createUrl("{\"originalUrl\": \"https://example.com\", \"customAlias\": \"" + alias + "\"}");
        // ⚠️ 欄位名是 customAlias，不是 alias。
        //    Jackson 預設安靜忽略不認識的欄位 → 打錯字不會報錯，只會讓 alias 沒被設定

        mockMvc.perform(get("/" + alias))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com"));
    }

    /**
     * 擁有者走完整條路：真的 JWT → 真的 SecurityFilterChain → controller → service → 真的 DB。
     *
     * <p>這是唯一能證明「JWT filter 放進 SecurityContext 的 principal name，就是 AnalyticsService 拿去查 user 的 email」的測試：
     * AnalyticsControllerTest 的 principal 是手動捏的，AnalyticsServiceTest 把 repository 全 mock 了。
     * 若哪天 JWT 的 subject 改成 user id → 單元測試、slice test 全綠，只有這裡會變成 403。
     * 看起來和 slice test 重複，但它守的是「零件之間的接縫」—— 別刪。
     *
     * <p>buckets 長度 7：連結剛建立、沒有任何點擊 → DB 回空結果，7 天全是 service 補上的 0。
     */
    @Test
    void getUrlStats_shouldReturn200WithStats() throws Exception {
        // createUrl 會消耗 POST /api/urls 的限流額度（同一個 Spring context 共用一個 RateLimitFilter）；
        //    整合測試的額度已在 IntegrationTestBase 調大
        String body = createUrl("{\"originalUrl\": \"https://example.com\"}");
        String shortCode = JsonPath.read(body, "$.shortCode");

        mockMvc.perform(get("/api/urls/" + shortCode + "/stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allTimeClicks").value(0))
                .andExpect(jsonPath("$.daily.timezone").value("UTC"))
                .andExpect(jsonPath("$.daily.buckets.length()").value(7));
    }

    /**
     * stats 端點沒帶 JWT → 401。
     *
     * <p>⚠️ 這個測試證明的是「security 規則涵蓋這條路徑」，不是「這條端點存在」：
     * SecurityFilterChain 跑在 DispatcherServlet 之前，沒帶身份的請求在路由之前就被擋下。
     * 把 controller 的路徑打錯成 /{code}/stat，這裡照樣綠 —— 端點存在與否由上面的 200 測試證明。
     *
     * <p>和 getApiUrls_shouldReturn401_whenNoJwt 的分工：那個守整個 /api/urls/** 前綴（任意路徑），
     * 這個釘住 stats 這條具體路徑。有人為了「前端方便」替 stats 加一條 permitAll → 請求進到 controller，
     * principal 是 null → NPE 被 catch-all 轉成 500 → 這裡紅。
     */
    @Test
    void getUrlStats_shouldReturn401_whenNoJwt() throws Exception {
        mockMvc.perform(get("/api/urls/b/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void createUrl_shouldReturn401AndSaveNothing_whenNoJwtAndAnonymousLinksDisabled() throws Exception {
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\": \"https://example.com\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));

        assertThat(urlRepo.count()).isZero();
    }

    @Test
    void apiDocs_shouldReturn401_whenApiDocsSettingDisabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    /**
     * 建立短網址並回傳 response body（帶 JWT，共用）
     */
    private String createUrl(String json) throws Exception {
        return mockMvc.perform(post("/api/urls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}
