package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.service.AnalyticsService;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

public class StatsConcurrencyLimitIntegrationTest extends IntegrationTestBase {

    @Autowired
    AnalyticsService analyticsService;

    @MockitoBean
    UserService userService;

    @Autowired
    private UrlService urlService;

    @Test
    void getUrlStats_shouldRejectImmediately_whenTwoAreRunning() throws InterruptedException {
        int threads = 3;
        CountDownLatch entered = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);

        when(userService.getAuthenticatedUser(any())).thenAnswer(invocation -> {
            entered.countDown();
            release.await();
            throw new IllegalStateException("stop here");
        });

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            try {
                // first
                pool.submit(() -> {
                    analyticsService.getUrlStats("abc", "a@example.com");
                });
                // second
                pool.submit(() -> {
                    analyticsService.getUrlStats("abc", "a@example.com");
                });

                assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();

                Future<?> third = pool.submit(() -> {
                    analyticsService.getUrlStats("abc", "a@example.com");
                });

                assertThatThrownBy(() -> third.get(5, TimeUnit.SECONDS))
                        .hasCauseInstanceOf(InvocationRejectedException.class);
            } finally {
                release.countDown();
            }
        }
    }

    @Test
    void getUrlStats_shouldFreeTheSlot_whenTheCallThrows() {
        when(userService.getAuthenticatedUser(any())).thenThrow(new IllegalStateException("stop here"));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> analyticsService.getUrlStats("abc", "a@example.com"))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
