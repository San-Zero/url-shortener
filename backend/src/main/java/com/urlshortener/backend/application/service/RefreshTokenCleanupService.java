package com.urlshortener.backend.application.service;

import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class RefreshTokenCleanupService {

    static final Duration RETENTION = Duration.ofDays(7);

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    public RefreshTokenCleanupService(RefreshTokenRepository refreshTokenRepository, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 4 * * *", zone = "UTC")
    @Transactional
    public void purgeExpired() {
        ZonedDateTime cutoff = ZonedDateTime.now(clock).minus(RETENTION);
        int deleted = refreshTokenRepository.deleteExpiredBefore(cutoff);

        log.info("Purged {} refresh tokens that expired before {}", deleted, cutoff);
    }
}
