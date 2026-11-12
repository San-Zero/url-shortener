package com.urlshortener.backend.infrastructure.config;

import com.urlshortener.backend.infrastructure.security.RateLimitProperties;
import io.github.bucket4j.Bucket;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClickRecordingConfig {

    @Bean
    public Bucket clickRecordingBudget(RateLimitProperties rateLimitProperties) {
        RateLimitProperties.ClickRecording limit = rateLimitProperties.clickRecording();
        return Bucket.builder()
                .addLimit(l -> l.capacity(limit.capacity()).refillGreedy(limit.refillToken(), limit.refillPeriod()))
                .build();
    }
}
