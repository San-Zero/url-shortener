package com.urlshortener.backend.application.service;

import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import io.github.bucket4j.Bucket;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ClickService {

    private final AtomicLong clickEventDropCount = new AtomicLong(0);

    private final ClickEventRepository clickEventRepository;
    private final Bucket clickRecordingBudget;

    public ClickService(ClickEventRepository clickEventRepository, Bucket clickRecordingBudget) {
        this.clickEventRepository = clickEventRepository;
        this.clickRecordingBudget = clickRecordingBudget;
    }

    @Async
    public void record(Long urlId, ZonedDateTime clickedAt, String ipAddress, String userAgent) {
        // 全站寫入上限；只在第 1 次和每 1000 次 log，否則灌水會從 DB 搬到 log 檔
        if (!clickRecordingBudget.tryConsume(1)) {
            long n = clickEventDropCount.incrementAndGet();

            if (n == 1 || n % 1000 == 0) {
                log.warn("Click event dropped, total dropped: {}", n);
            }
            return;
        }

        ClickEvent clickEvent = ClickEvent.builder()
                .id(null)
                .urlId(urlId)
                .clickedAt(clickedAt)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .country(null)
                .build();
        clickEventRepository.save(clickEvent);
    }
}
