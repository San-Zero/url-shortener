package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.domain.model.RefreshToken;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class RefreshTokenRepositoryIntegrationTest extends IntegrationTestBase {

    private static final ZonedDateTime NOW = ZonedDateTime.parse("2026-11-21T00:00:00Z");

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Autowired
    UserRepository userRepository;

    private Long userId;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(User.builder()
                .email("refresh-repo-test@example.com")
                .passwordHash("not-a-real-hash")
                .createdAt(NOW.minusDays(1))
                .build());
        userId = user.getId();
    }

    @Test
    void markUsed_shouldSucceedOnlyOnce() {
        saveToken("hash-unused", NOW.plusDays(7), null);

        assertThat(refreshTokenRepository.markUsed("hash-unused", NOW)).isEqualTo(1);
        assertThat(refreshTokenRepository.markUsed("hash-unused", NOW)).isZero();

        RefreshToken found =
                refreshTokenRepository.findByTokenHash("hash-unused").orElseThrow();
        assertThat(found.getUsedAt()).isNotNull();
        assertThat(found.getUsedAt().toInstant()).isEqualTo(NOW.toInstant());
    }

    @Test
    void markUsed_shouldNotSucceed_whenTokenIsExpired() {
        saveToken("hash-expired", NOW.minusSeconds(1), null);

        assertThat(refreshTokenRepository.markUsed("hash-expired", NOW)).isZero();
    }

    @Test
    void markUsed_shouldNotSucceed_whenTokenIsRevoked() {
        saveToken("hash-revoked", NOW.plusDays(7), NOW.minusHours(1));

        assertThat(refreshTokenRepository.markUsed("hash-revoked", NOW)).isZero();
    }

    @Test
    void revokeFamily_shouldRevokeOnlyThatFamily_once() {
        UUID family = UUID.randomUUID();
        UUID otherFamily = UUID.randomUUID();
        saveToken("hash-a", family, NOW.plusDays(7), null);
        saveToken("hash-b", family, NOW.plusDays(7), null);
        saveToken("hash-other", otherFamily, NOW.plusDays(7), null);

        assertThat(refreshTokenRepository.revokeFamily(family, NOW)).isEqualTo(2);
        assertThat(refreshTokenRepository.revokeFamily(family, NOW)).isZero();

        assertThat(refreshTokenRepository
                        .findByTokenHash("hash-a")
                        .orElseThrow()
                        .getRevokedAt()
                        .toInstant())
                .isEqualTo(NOW.toInstant());
        assertThat(refreshTokenRepository
                        .findByTokenHash("hash-b")
                        .orElseThrow()
                        .getRevokedAt())
                .isNotNull();
        assertThat(refreshTokenRepository
                        .findByTokenHash("hash-other")
                        .orElseThrow()
                        .getRevokedAt())
                .isNull();
    }

    @Test
    void deleteExpiredBefore_shouldDeleteOnlyRowsThatExpiredBeforeTheCutoff() {
        ZonedDateTime cutoff = NOW.minusDays(7);
        saveToken("hash-long-expired", cutoff.minusSeconds(1), null);
        saveToken("hash-at-cutoff", cutoff, null);
        saveToken("hash-used-still-valid", NOW.plusDays(3), null);
        refreshTokenRepository.markUsed("hash-used-still-valid", NOW); // reuse detection reads this row

        assertThat(refreshTokenRepository.deleteExpiredBefore(cutoff)).isEqualTo(1);

        assertThat(refreshTokenRepository.findByTokenHash("hash-long-expired")).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash("hash-at-cutoff")).isPresent();
        assertThat(refreshTokenRepository.findByTokenHash("hash-used-still-valid"))
                .isPresent();
    }

    private void saveToken(String tokenHash, ZonedDateTime expiresAt, ZonedDateTime revokedAt) {
        saveToken(tokenHash, UUID.randomUUID(), expiresAt, revokedAt);
    }

    private void saveToken(String tokenHash, UUID familyId, ZonedDateTime expiresAt, ZonedDateTime revokedAt) {
        refreshTokenRepository.save(RefreshToken.builder()
                .tokenHash(tokenHash)
                .userId(userId)
                .familyId(familyId)
                .expiresAt(expiresAt)
                .revokedAt(revokedAt)
                .createdAt(NOW.minusDays(1))
                .build());
    }
}
