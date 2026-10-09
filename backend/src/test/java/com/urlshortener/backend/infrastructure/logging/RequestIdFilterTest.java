package com.urlshortener.backend.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 驗 RequestIdFilter 本身的行為（P3-04 Step 2）：每個 request 產生一個 id，同時放進 MDC 與 response header，結束後清掉 MDC。
 *
 * <p>MockHttpServletResponse 不模擬「commit 後 header 被丟掉」，header 在真實 Tomcat 上帶不帶得出去由 RequestIdHeaderIntegrationTest 驗。
 */
public class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void clearMDC() {
        // 清除 MDC，避免影響其他測試
        MDC.clear();
    }

    /**
     * chain 裡（= 之後的 filter、controller）拿得到 requestId，且與回給 client 的 header 是同一個值：client 回報問題時，憑這個 id 就查得到整個 request 的 log。
     * 結束後 MDC 要全空——Tomcat 執行緒會被下一個 request 重用，殘留的值會讓 log 張冠李戴。
     */
    @Test
    void doFilter_shouldExposeSameIdInMdcAndHeader_andClearMdcAfterwards() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> idSeenInChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> {
            idSeenInChain.set(MDC.get("requestId"));
            MDC.put("shortCode", "abc"); // 模擬內層放的 key（例如 JwtAuthenticationFilter 的 userId）：也必須被清掉
        });

        assertThat(idSeenInChain.get()).isNotBlank().isEqualTo(response.getHeader("X-Request-ID"));
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }

    /**
     * chain 丟例外時 MDC 也要被清掉（清理寫在 finally），而且例外要照常往外傳——吞掉的話，原本的 500 會變成空白的 200。
     */
    @Test
    void doFilter_shouldClearMdcEvenIfExceptionIsThrown() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
                    throw new RuntimeException("Simulated exception");
                }))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Simulated exception");

        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
    }
}
