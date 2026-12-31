package com.urlshortener.backend.infrastructure.quota;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.infrastructure.security.RateLimitProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

public class InMemoryAnonymousLinkQuotaTest {

    @Test
    void tryAcquire_shouldRefuse_whenAnonymousQuotaCapacityIsUsedUp() {
        // AnonymousCreate 的容量刻意比 AnonymousQuota 大：adapter 讀成 anonymousCreate()時第三次會放行，最後一行就會紅
        RateLimitProperties properties = new RateLimitProperties(
                new RateLimitProperties.Login(5, 1, Duration.ofMinutes(1)),
                new RateLimitProperties.Register(30, 1, Duration.ofMinutes(10)),
                new RateLimitProperties.Refresh(20, 5, Duration.ofMinutes(1)),
                new RateLimitProperties.Logout(10, 1, Duration.ofMinutes(1)),
                new RateLimitProperties.AnonymousCreate(5, 1, Duration.ofHours(1)),
                new RateLimitProperties.GenerateShortCode(10, 1, Duration.ofSeconds(6)),
                new RateLimitProperties.Redirect(60, 1, Duration.ofSeconds(1)),
                new RateLimitProperties.ClickRecording(1000, 20, Duration.ofSeconds(1)),
                new RateLimitProperties.AnonymousQuota(2, 1, Duration.ofDays(1)),
                new RateLimitProperties.Stats(30, 1, Duration.ofSeconds(6)),
                new RateLimitProperties.ManageLinks(60, 1, Duration.ofSeconds(1)));
        InMemoryAnonymousLinkQuota quota = new InMemoryAnonymousLinkQuota(properties);

        assertThat(quota.tryAcquire()).isTrue();
        assertThat(quota.tryAcquire()).isTrue();
        assertThat(quota.tryAcquire()).isFalse();
    }
}
