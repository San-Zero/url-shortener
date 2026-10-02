package com.urlshortener.backend.infrastructure.config;

import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.task.ThreadPoolTaskExecutorCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig {

    private final AtomicLong rejectedCount = new AtomicLong(0);

    @Bean
    public ThreadPoolTaskExecutorCustomizer threadPoolTaskExecutorCustomizer() {
        return executor -> executor.setRejectedExecutionHandler((runnable, exec) -> {
            // TODO(P3-05): replace by Micrometer Counter
            long n = rejectedCount.incrementAndGet();

            if (n == 1 || n % 1000 == 0) {
                log.warn(" Async task dropped (queue full), total dropped: {}", n);
            }
        });
    }
}
