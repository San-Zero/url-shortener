package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * 驗 actuator 的暴露與保護（P3-05 Step 5）：probe 在主 port 公開、actuator 本體只在 management port、暴露白名單只有 health 與 metrics。
 *
 * <p>為什麼不用 MockMvc：MockMvc 不開 port，而且 MOCK 環境根本不建 management 子 context
 * （ChildManagementContextInitializer：父 context 沒有真的 web server 就直接 return）。management port 只存在於 RANDOM_PORT 的真實 server 上。
 *
 * <p>為什麼覆寫 app.short-code.pattern：預設的 pattern 讓 redirect 的 permitAll 規則匹配「任何一段路徑」，
 * /livez、/readyz、/actuator 都會被它巧合放行 → 刪掉 SecurityConfig 裡的 actuator 規則，測試照樣綠。
 * 改成只認數字後，能放行它們的只剩 EndpointRequest 的兩條規則。⚠️ 這個覆寫不是多餘的，不要刪。
 * 代價：設定不同，這個類別會多啟動一個 Spring context（不能共用其他整合測試的快取）；這裡的 redirect 也只認數字，本類別不測 redirect。
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "app.short-code.pattern=[0-9]+")
@AutoConfigureTestRestTemplate
public class ActuatorIntegrationTest extends IntegrationTestBase {

    // 相對路徑會自動補上主 port；完整 URL 則原封不動送出 → management(...) 靠這點打到 management port
    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    JwtTokenProvider jwtTokenProvider;

    // RANDOM_PORT 會把 application.yaml 的 8081 也改成隨機 port，所以不能寫死 8081
    @LocalManagementPort
    int managementPort;

    private String management(String path) {
        return "http://localhost:" + managementPort + path;
    }

    /**
     * probe 是給平台（compose healthcheck、K8s）打的，所以放在公開的主 port、不需要 token。
     * 公開 port 不能洩漏細節：show-details: always 只影響 management port 的 /actuator/health，自動建立的 probe group 寫死不顯示 components。
     *
     * <p>守住 SecurityConfig 的 toAdditionalPaths 規則：刪掉它 → 401 紅燈。
     * （若同時拿掉類別上的 pattern 覆寫，刪規則也照樣綠——這就是巧合放行。）
     */
    @ParameterizedTest
    @ValueSource(strings = {"/livez", "/readyz"})
    void probes_shouldBePublicOnMainPort_withoutDetails(String path) {
        ResponseEntity<String> response = restTemplate.getForEntity(path, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).doesNotContain("components");
    }

    /**
     * management port 的 health 不帶 token 也拿得到：保護靠「這個 port 只在內網」，不靠認證。
     *
     * <p>守住 toAnyEndpoint() 規則：刪掉它 → 401 紅燈。
     * 狀態碼放第一個斷言：規則被刪時 body 是 null，先跑 JsonPath 只會得到看不出原因的 IllegalArgumentException。
     * 讀 $.status 而不是 contains("UP")：每個 component 也都有 "UP"，整體 DOWN 時 contains 照樣通過。
     */
    @Test
    void managementHealth_shouldBePublicOnManagementPort() {
        ResponseEntity<String> response = restTemplate.getForEntity(management("/actuator/health"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(JsonPath.read(response.getBody(), "$.status").toString()).isEqualTo("UP");
    }

    /**
     * 暴露白名單：discovery 頁的 _links 列出每個暴露的 endpoint，所以它就是白名單本身。
     * health-path、metrics-requiredMetricName 是帶參數的路徑（/actuator/health/{*path}、/actuator/metrics/{requiredMetricName}）。
     *
     * <p>用 containsOnlyKeys 而不是 containsKeys：白名單要擋的是「多出來的」——有人在 exposure.include 加了 env，
     * containsKeys("health", "metrics") 照樣通過，只有 containsOnlyKeys 會紅。標準答案寫死在測試裡，不去問被測物。
     *
     * <p>不用「打一個沒暴露的 endpoint 看它被拒」：那只證明我挑的那一個沒暴露（P4-03 後帶 token 打 /actuator/env 是 404），
     * 證明不了「沒有其他多出來的」。白名單要回答的是「還有誰」，只有把全部列出來再 containsOnlyKeys 才答得了。
     * 這條也證明 toAnyEndpoint() 涵蓋 discovery 頁：pattern 覆寫後，redirect 規則不再巧合放行 /actuator。
     */
    @Test
    void exposure_shouldBeOnlyHealthAndMetrics() {
        ResponseEntity<String> response = restTemplate.getForEntity(management("/actuator"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> links = JsonPath.read(response.getBody(), "$._links");
        assertThat(links).containsOnlyKeys("self", "health", "health-path", "metrics", "metrics-requiredMetricName");
    }

    /**
     * actuator 不在公開的主 port 上（相對路徑 → 主 port）。
     *
     * <p>守住 management.server.port：註解掉它 → actuator 回到主 port，toAnyEndpoint() 在主 port 也匹配 → 200 紅燈。
     * 這時只有這條和下一條會紅：port 相同時 local.management.port 是 local.server.port 的別名，其他測試改打主 port 照樣綠——
     * 這兩條是「actuator 不在公開 port」的守門員。
     *
     * <p>401 只證明「不公開」，沒證明「主 port 根本沒有 actuator」——那是下一個測試的工作。
     * 所以名稱叫 shouldNotBePublic；shouldNotBeServed 是下一個測試。
     */
    @Test
    void actuator_shouldNotBePublicOnMainPort() {
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    /**
     * 主 port 根本沒有 actuator：帶有效 token 也是 404（找不到 handler → NoResourceFoundException →
     * about:blank）。
     *
     * <p>守住上一個測試漏掉的情況：拿掉 management.server.port，同時拿掉 toAnyEndpoint() 規則 →
     * actuator 回到主 port、但需要認證。不帶 token 照樣 401（上一個測試綠），帶 token 卻是
     * 200（這條紅）。
     * token 直接用 JwtTokenProvider 簽，email 不必真的註冊過。
     */
    @Test
    void actuator_shouldNotBeServedOnMainPort_evenWithToken() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(jwtTokenProvider.generateToken("probe@example.com", 1L));

        ResponseEntity<String> response =
                restTemplate.exchange("/actuator/health", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(JsonPath.read(response.getBody(), "$.type").toString()).isEqualTo("about:blank");
    }
}
