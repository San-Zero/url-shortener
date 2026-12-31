package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.DailyLinkLimitReachedException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

// 不可加 @Transactional：並發測試的其他執行緒看不到還沒 commit 的帳號。資料會留著，所以每個測試用不同的 email
@TestPropertySource(properties = "app.account-limits.links-per-day=3")
public class DailyLinkLimitIntegrationTest extends IntegrationTestBase {

    private static final int LIMIT = 3;

    @Autowired
    UserService userService;

    @Autowired
    UrlService urlService;

    @Test
    void generateShortUrl_shouldNotShareTheLimitBetweenAccounts() {
        String alice = register("daily-limit-alice@example.com");
        String bob = register("daily-limit-bob@example.com");
        for (int i = 0; i < LIMIT; i++) {
            createLink(alice);
        }

        assertThatThrownBy(() -> createLink(alice)).isInstanceOf(DailyLinkLimitReachedException.class);
        assertThatCode(() -> createLink(bob)).doesNotThrowAnyException();
    }

    // 守住「先鎖帳號再查額度」：拿掉 lockById，或改成先查再鎖，8 個請求都會查到額度沒滿
    @Test
    void generateShortUrl_shouldNotExceedTheLimit_whenRequestsAreConcurrent() throws Exception {
        String email = register("daily-limit-concurrent@example.com");

        int threads = 8;
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    startGate.await(); // 全部先在這裡等
                    try {
                        createLink(email);
                        return true;
                    } catch (DailyLinkLimitReachedException e) {
                        return false;
                    }
                }));
            }
            startGate.countDown(); // 同時放行
        } // close() 會等所有工作做完

        int successes = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                successes++;
            }
        }
        assertThat(successes).isEqualTo(LIMIT);
    }

    private String register(String email) {
        userService.register(new RegisterRequest(email, "password"));
        return email;
    }

    private void createLink(String email) {
        urlService.generateShortUrl(new CreateUrlRequest("https://example.com", null, null), email);
    }
}
