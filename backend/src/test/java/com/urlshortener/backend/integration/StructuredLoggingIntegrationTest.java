package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;

/**
 * 驗預設 profile 的 log 真的是 JSON，而且 requestId、cacheKey 是頂層欄位（P3-04 Step 5）。
 *
 * <p>欄位名稱是對 log 平台（Kibana / Loki）的契約：改名會讓既有的查詢與 dashboard 失效。
 *
 * <p>OutputCaptureExtension 替換的是全域的 System.out，Logback 的 ConsoleAppender 每次寫入都經過 System.out，
 * 所以 Tomcat 執行緒印的 log 也抓得到。annotation 與 RequestIdHeaderIntegrationTest 相同，Spring 會重用同一個快取的 context。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ExtendWith(OutputCaptureExtension.class)
public class StructuredLoggingIntegrationTest extends IntegrationTestBase {

    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    @Autowired
    StringRedisTemplate redis;

    /**
     * 讀到壞掉的快取值時印的 WARN：整行解析得成 JSON；requestId 等於 response header（同一個 request 的 log 串得起來）；
     * cacheKey 是獨立欄位（在 Kibana 可以直接篩選、統計，不用切字串）。
     */
    @Test
    void unreadableCacheWarning_shouldBeJson_withRequestIdAndCacheKeyAsTopLevelFields(CapturedOutput output)
            throws Exception {
        String email = "unreadable-cache-warning@example.com";
        userService.register(new RegisterRequest(email, "password123"));
        String shortCode = urlService
                .generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email)
                .getShortCode();
        String cacheKey = "url:v2:" + shortCode; // 刻意寫死：順便釘住 cache key 的格式
        redis.opsForValue().set(cacheKey, "not-json"); // 故意放壞掉的值，觸發 WARN

        ResponseEntity<Void> response =
                restTemplate.withRedirects(HttpRedirects.DONT_FOLLOW).getForEntity("/" + shortCode, Void.class);

        String line = output.getOut()
                .lines()
                .filter(l -> l.contains("Unreadable cache value"))
                .findFirst()
                .orElseThrow();
        JsonNode warn = new ObjectMapper().readTree(line); // 不是 JSON 會直接丟例外

        assertThat(warn.path("level").asText()).isEqualTo("WARN");

        assertThat(warn.path("requestId").asText())
                .isEqualTo(response.getHeaders().getFirst("X-Request-ID"));
        assertThat(warn.path("cacheKey").asText()).isEqualTo(cacheKey);
    }
}
