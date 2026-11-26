package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 「別人的連結動不了」走完整條真的路：真的 token → JwtAuthenticationFilter → controller → service → DB。
 *
 * <p>UrlServiceTest 的 repository、controller slice test 的 service 都是 mock，只證明各自那一段；
 * 零件之間的接縫（例如 token 裡的身分沒有正確傳到擁有者檢查）只有這裡看得到。看起來和它們重複，別刪。
 */
@AutoConfigureMockMvc
public class UrlOwnershipIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    UrlService urlService;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    // 不走 /api/auth/register、/login：有限流，整個套件共用額度。token 照樣要經過真的 JwtAuthenticationFilter。
    private String registerAndIssueToken(String email) {
        User user = userService.register(new RegisterRequest(email, "password"));
        return jwtTokenProvider.generateToken(email, user.getId());
    }

    /**
     * 只斷言 403 不夠，三個斷言各抓一種錯：
     *
     * <ol>
     *   <li>{@code type}：403 必須來自擁有者檢查（{@code /problems/access-denied}）。filter 層的 403 是
     *       {@code about:blank}——例如有人重新打開 CSRF 防護，DELETE 在 filter 就被擋，擁有者檢查根本沒跑，只看狀態碼照樣綠。
     *   <li>DB 仍是啟用：{@code deactivate} 刻意沒有 {@code @Transactional}，例外不會 rollback。
     *       擁有者檢查被搬到 {@code save} 之後 → 回應還是 403，連結卻已經停用（實驗過：紅在這個斷言）。
     *   <li>{@code GET} → 302：使用者看到的行為。它不能取代上一個斷言：cache 的值沒有停用狀態，
     *       而改壞的版本也跳過了 evict，cache 被預熱過的話照樣 302。所以 DELETE 之前不要先打 {@code GET}。
     * </ol>
     */
    @Test
    void deactivate_shouldReturn403AndLeaveLinkActive_whenRequesterIsNotOwner() throws Exception {
        String ownerEmail = "ownership-delete-owner@example.com";
        userService.register(new RegisterRequest(ownerEmail, "password"));
        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), ownerEmail)
                .getShortCode();

        String strangerToken = registerAndIssueToken("ownership-delete-stranger@example.com");

        mockMvc.perform(delete("/api/urls/{shortCode}", shortCode).header("Authorization", "Bearer " + strangerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/problems/access-denied"));

        assertThat(urlService.findByCodeIncludingExpired(shortCode))
                .map(Url::isActive)
                .contains(true);
        mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());
    }

    /**
     * {@code type} 斷言的理由同上一個測試。stats 是唯讀的，不會改資料，所以不查 DB；最後的 302 只證明連結照常能用。
     */
    @Test
    void stats_shouldReturn403_whenRequesterIsNotOwner() throws Exception {
        String ownerEmail = "ownership-stats-owner@example.com";
        userService.register(new RegisterRequest(ownerEmail, "password"));
        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), ownerEmail)
                .getShortCode();

        String strangerToken = registerAndIssueToken("ownership-stats-stranger@example.com");

        mockMvc.perform(get("/api/urls/{shortCode}/stats", shortCode)
                        .header("Authorization", "Bearer " + strangerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/problems/access-denied"));

        mockMvc.perform(get("/" + shortCode)).andExpect(status().isFound());
    }
}
