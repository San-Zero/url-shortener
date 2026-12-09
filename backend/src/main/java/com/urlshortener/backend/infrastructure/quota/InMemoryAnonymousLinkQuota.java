package com.urlshortener.backend.infrastructure.quota;

import com.urlshortener.backend.domain.port.AnonymousLinkQuota;
import com.urlshortener.backend.infrastructure.security.RateLimitProperties;
import io.github.bucket4j.Bucket;
import org.springframework.stereotype.Component;

@Component
public class InMemoryAnonymousLinkQuota implements AnonymousLinkQuota {

    private final Bucket bucket;

    public InMemoryAnonymousLinkQuota(RateLimitProperties rateLimitProperties) {
        RateLimitProperties.AnonymousQuota limit = rateLimitProperties.anonymousQuota();
        this.bucket = Bucket.builder()
                .addLimit(l -> l.capacity(limit.capacity()).refillGreedy(limit.refillToken(), limit.refillPeriod()))
                .build();
    }

    @Override
    public boolean tryAcquire() {
        return bucket.tryConsume(1);
    }
}
