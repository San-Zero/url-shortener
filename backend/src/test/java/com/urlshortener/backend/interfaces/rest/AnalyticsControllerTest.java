package com.urlshortener.backend.interfaces.rest;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.UrlStatsResponse;
import com.urlshortener.backend.application.dto.UrlStatsResponse.Bucket;
import com.urlshortener.backend.application.dto.UrlStatsResponse.Daily;
import com.urlshortener.backend.application.service.AnalyticsService;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * AnalyticsController 只有三行、沒有 if／try —— 這層測的不是邏輯，是「接線」：
 *
 * <ul>
 *   <li>路由：GET /api/urls/{code}/stats 接得到
 *   <li>參數：path variable 與 principal 的 email 原樣交給 service、沒有傳反（靠確切值 stub）
 *   <li>JSON 契約：欄位名、巢狀結構、日期格式（Java 名字 = JSON 欄位名，IDE 一個 Rename 就改了 API）
 *   <li>例外轉換：GlobalExceptionHandler（@WebMvcTest 會一起載入 @RestControllerAdvice）把 domain 例外轉成 403／404
 * </ul>
 *
 * <p>不在這層測：擁有權、UTC 切天、補零 → AnalyticsServiceTest；401 → SecurityRoutingIntegrationTest
 * （這裡 addFilters = false 把 security filter 關掉了）。
 */
@Import(ProblemDetailResponseWriter.class)
@WebMvcTest(AnalyticsController.class) // 只載入這個 controller ＋ advice ＋ Jackson，不掃 @Service
@AutoConfigureMockMvc(addFilters = false)
public class AnalyticsControllerTest {

    @Autowired
    MockMvc mockMvc;

    // 只 mock 一層：mock 不會呼叫 AnalyticsService 的建構子，所以它自己的依賴（repository、Clock）都不用管
    @MockitoBean
    AnalyticsService analyticsService;

    // ─────────────────────────────────────────
    // GET /api/urls/{code}/stats — 擁有者 → 200 ＋ 統計 JSON（契約）
    // ─────────────────────────────────────────
    @Test
    void getUrlStats_shouldReturn200WithUrlStats() throws Exception {
        // ── Arrange ──────────────────────────────
        // 確切值 stub（不用 any()）：controller 若把 code 與 email 傳反或傳錯，mock 回 null → body 是空的
        //   → 下面每一個 jsonPath 都紅。所以不需要另外 verify 參數。
        // 只放 2 個 bucket：「一定是 7 天」是 service 的規則；controller 只負責把拿到的東西原樣轉成 JSON。
        when(analyticsService.getUrlStats("b", "owner@example.com"))
                .thenReturn(new UrlStatsResponse(
                        42L,
                        new Daily(
                                "UTC",
                                List.of(
                                        new Bucket(LocalDate.parse("2026-10-02"), 0L),
                                        new Bucket(LocalDate.parse("2026-10-03"), 5L)))));

        // ── Act & Assert ─────────────────────────
        // principal(...)：filter 關掉了，沒有 JWT filter 幫忙放身份 → 手動塞一個，controller 用 getName() 讀出 email
        mockMvc.perform(get("/api/urls/b/stats").principal(() -> "owner@example.com"))
                .andExpect(status().isOk()) // 不是 302 FOUND：資料就在 body 裡，客戶端不需要再做任何事
                // 以下每一行都在釘住契約 —— 在 DTO 按 Rename，service 測試照綠，只有這裡會紅
                .andExpect(jsonPath("$.allTimeClicks").value(42))
                .andExpect(jsonPath("$.daily.timezone").value("UTC")) // 時區跟它影響的每日資料放同一層
                // ⚠️ 日期是「字串」：Boot 預設關掉 WRITE_DATES_AS_TIMESTAMPS；若有人自己 new ObjectMapper，會變成 [2026,10,2]
                .andExpect(jsonPath("$.daily.buckets[0].date").value("2026-10-02"))
                .andExpect(jsonPath("$.daily.buckets[0].clicks").value(0))
                .andExpect(jsonPath("$.daily.buckets[1].date").value("2026-10-03"))
                .andExpect(jsonPath("$.daily.buckets[1].clicks").value(5));
    }

    // ─────────────────────────────────────────
    // GET /api/urls/{code}/stats — service 拒絕存取 → 403
    // ─────────────────────────────────────────
    @Test
    void getUrlStats_shouldReturn403_whenAccessDenied() throws Exception {
        // ── Arrange ──────────────────────────────
        // 這裡不區分「不是擁有者」或「email 查不到」—— 那是 service 的判斷，AnalyticsServiceTest 各自測過。
        // 這層只驗：service 丟出 UrlAccessDeniedException → GlobalExceptionHandler 轉成 403。
        // ⚠️ import 的是 domain.exception.UrlAccessDeniedException，不是 Spring Security 的 AccessDeniedException
        //    （後者會被 Exception.class catch-all 接走，變成 500）
        when(analyticsService.getUrlStats("b", "other@example.com"))
                .thenThrow(new UrlAccessDeniedException("You do not have permission to view stats for this URL"));

        // ── Act & Assert ─────────────────────────
        mockMvc.perform(get("/api/urls/b/stats").principal(() -> "other@example.com"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/problems/access-denied")); // 錯誤碼也是契約：前端靠它決定要顯示什麼
    }

    // ─────────────────────────────────────────
    // GET /api/urls/{code}/stats — code 不存在 → 404
    // ─────────────────────────────────────────
    @Test
    void getUrlStats_shouldReturn404_whenUrlDoesNotExist() throws Exception {
        // ── Arrange ──────────────────────────────
        // 這個 404 來自 GlobalExceptionHandler，不是 Spring MVC「找不到路由」：路徑本身是對的，是 service 查不到這個 code。
        // （真的找不到路由也是 404，但 type 是 about:blank —— 框架的 NoResourceFoundException。這兩種 404 靠 type 區分）
        when(analyticsService.getUrlStats("nope", "owner@example.com"))
                .thenThrow(new UrlNotFoundException("Short code not found: nope"));

        // ── Act & Assert ─────────────────────────
        mockMvc.perform(get("/api/urls/nope/stats").principal(() -> "owner@example.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/problems/url-not-found"));
    }

    @Test
    void getUrlStats_shouldReturn503_whenTooManyAreRunning() throws Exception {
        when(analyticsService.getUrlStats("b", "owner@example.com"))
                .thenThrow(new InvocationRejectedException("internal text", analyticsService));

        // ── Act & Assert ─────────────────────────
        mockMvc.perform(get("/api/urls/b/stats").principal(() -> "owner@example.com"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("/problems/stats-busy"))
                .andExpect(jsonPath("$.detail")
                        .value("Too many statistics requests are running. Please try again shortly."))
                .andExpect(header().doesNotExist("Retry-After"));
    }
}
