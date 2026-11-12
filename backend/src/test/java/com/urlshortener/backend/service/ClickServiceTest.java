package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.urlshortener.backend.application.service.ClickService;
import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import io.github.bucket4j.Bucket;
import java.time.Duration;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class ClickServiceTest {

    @Mock
    ClickEventRepository mockClickEventRepository;

    ClickService clickService;

    @BeforeEach
    void setUp() {
        clickService = new ClickService(
                mockClickEventRepository,
                Bucket.builder()
                        .addLimit(l -> l.capacity(2).refillGreedy(1, Duration.ofHours(1)))
                        .build());
    }

    @Test
    void record_shouldSaveEventWithGivenFields() {
        // ── Arrange ──────────────────────────────
        Long urlId = 1L;
        ZonedDateTime clickedAt = ZonedDateTime.parse("2026-10-02T00:00:00Z");
        String ipAddress = "127.0.0.1";
        String userAgent = "Mozilla/5.0";

        // ── Act ──────────────────────────────────
        clickService.record(urlId, clickedAt, ipAddress, userAgent);

        // ── Assert ───────────────────────────────
        ArgumentCaptor<ClickEvent> captor = ArgumentCaptor.forClass(ClickEvent.class);
        verify(mockClickEventRepository).save(captor.capture());
        ClickEvent savedEvent = captor.getValue();

        assertThat(savedEvent.getId()).isNull();
        assertThat(savedEvent.getCountry()).isNull();
        assertThat(savedEvent.getUrlId()).isEqualTo(urlId);
        assertThat(savedEvent.getClickedAt()).isEqualTo(clickedAt);
        assertThat(savedEvent.getIpAddress()).isEqualTo(ipAddress);
        assertThat(savedEvent.getUserAgent()).isEqualTo(userAgent);
    }

    @Test
    void record_shouldDropEvent_whenCapacityExhausted() {
        // ── Arrange ──────────────────────────────
        Long urlId = 1L;
        ZonedDateTime clickedAt = ZonedDateTime.parse("2026-10-02T00:00:00Z");
        String ipAddress = "127.0.0.1";
        String userAgent = "Mozilla/5.0";

        // ── Act ──────────────────────────────────
        for (int i = 0; i < 3; i++) {
            clickService.record(urlId, clickedAt, ipAddress, userAgent);
        }

        // ── Assert ───────────────────────────────
        verify(mockClickEventRepository, times(2)).save(any());
    }
}
