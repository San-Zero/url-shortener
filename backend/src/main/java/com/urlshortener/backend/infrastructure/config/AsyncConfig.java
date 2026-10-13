package com.urlshortener.backend.infrastructure.config;

import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.task.ThreadPoolTaskExecutorCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig {

    private final AtomicLong rejectedCount = new AtomicLong(0);

    @Bean
    public ThreadPoolTaskExecutorCustomizer threadPoolTaskExecutorCustomizer() {
        return executor -> executor.setRejectedExecutionHandler((runnable, exec) -> {
            long n = rejectedCount.incrementAndGet();

            if (n == 1 || n % 1000 == 0) {
                log.warn(" Async task dropped (queue full), total dropped: {}", n);
            }
        });
    }

    @Bean
    public TaskDecorator mdcTaskDecorator() {
        return task -> {
            // 呼叫端（request）執行緒：在 submit 的當下拍快照（ThreadPoolTaskExecutor 的 execute 裡呼叫 decorate）
            Map<String, String> context = MDC.getCopyOfContextMap();
            return () -> {
                // worker 執行緒：貼上快照 → 執行 → 清空（pool 的執行緒會被重用）
                if (context != null) {
                    MDC.setContextMap(context);
                }
                try {
                    task.run();
                } finally {
                    MDC.clear();
                }
            };
        };
    }

    @Bean
    public MeterBinder asyncRejectedTasksMetric() {
        return registry -> FunctionCounter.builder("async.tasks.rejected", rejectedCount, AtomicLong::get)
                .description("@Async tasks dropped because the executor queue was full")
                .register(registry);
    }
}
