package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 驗 X-Request-ID header 在真實 Tomcat 上真的回得到 client（P3-04 Step 2）。
 *
 * <p>為什麼不用 MockMvc：Tomcat 在 response commit（body 開始送出）之後會靜默丟掉 setHeader，MockHttpServletResponse 不會。
 * 所以 RequestIdFilter 必須在 chain 之前設 header——這個陷阱只有 RANDOM_PORT 的真實 server 測得出來。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class RequestIdHeaderIntegrationTest extends IntegrationTestBase {

    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    /** 最主要的公開路徑：redirect 的 302 也要帶 header。 */
    @Test
    void redirect_shouldCarryRequestIdHeader() {
        String email = "redirect-should-carry@example.com";
        userService.register(new RegisterRequest(email, "password123"));

        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();

        ResponseEntity<Void> response =
                restTemplate.withRedirects(HttpRedirects.DONT_FOLLOW).getForEntity("/" + shortCode, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }

    /**
     * 在 security filter chain 裡就被擋下的 401（沒進 controller）也要帶 header。
     * 守住「RequestIdFilter 排在 Spring Security 之前」（HIGHEST_PRECEDENCE）：被拒絕的 request 也查得到 log。
     */
    @Test
    void unauthenticatedRequest_shouldStillCarryRequestIdHeader() {
        ResponseEntity<Void> response = restTemplate.getForEntity("/api/urls/anything/stats", Void.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }

    /**
     * 有 body 的 response 也要帶 header。守住「setHeader 必須在 chain 之前」：
     * 把 setHeader 移到 finally 時只有這條會紅——302 和 401 沒有 body，在 chain 裡不會 commit，所以抓不到。
     */
    @Test
    void responseWithBody_shouldCarryRequestIdHeader() {
        ResponseEntity<String> response = restTemplate.getForEntity("/doesNotExist123", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }
}
