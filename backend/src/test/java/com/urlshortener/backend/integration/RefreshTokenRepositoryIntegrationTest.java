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

    private void saveToken(String tokenHash, ZonedDateTime expiresAt, ZonedDateTime revokedAt) {
        refreshTokenRepository.save(RefreshToken.builder()
                .tokenHash(tokenHash)
                .userId(userId)
                .familyId(UUID.randomUUID())
                .expiresAt(expiresAt)
                .revokedAt(revokedAt)
                .createdAt(NOW.minusDays(1))
                .build());
    }
}
