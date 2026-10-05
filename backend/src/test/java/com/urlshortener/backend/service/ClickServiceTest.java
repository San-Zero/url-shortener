package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.urlshortener.backend.application.service.ClickService;
import com.urlshortener.backend.domain.model.ClickEvent;
import com.urlshortener.backend.domain.port.ClickEventRepository;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class ClickServiceTest {

    ClickEventRepository mockClickEventRepository;
    ClickService clickService;

    @BeforeEach
    void setUp() {
        mockClickEventRepository = mock(ClickEventRepository.class);
        clickService = new ClickService(mockClickEventRepository);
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
}
