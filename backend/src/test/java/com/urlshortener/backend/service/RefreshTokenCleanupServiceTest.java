package com.urlshortener.backend.service;

import static org.mockito.Mockito.verify;

import com.urlshortener.backend.application.service.RefreshTokenCleanupService;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class RefreshTokenCleanupServiceTest {

    @Mock
    RefreshTokenRepository mockRefreshTokenRepository;

    @Test
    void purgeExpired_shouldDeleteRowsThatExpiredMoreThanSevenDaysAgo() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-25T04:00:00Z"), ZoneOffset.UTC);
        RefreshTokenCleanupService service = new RefreshTokenCleanupService(mockRefreshTokenRepository, clock);

        service.purgeExpired();

        verify(mockRefreshTokenRepository).deleteExpiredBefore(ZonedDateTime.parse("2026-11-18T04:00:00Z"));
    }
}
