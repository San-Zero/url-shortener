package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.RefreshToken;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {
    RefreshToken save(RefreshToken refreshToken);

    int markUsed(String tokenHash, ZonedDateTime now);

    int revokeFamily(UUID familyId, ZonedDateTime now);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    int deleteExpiredBefore(ZonedDateTime cutoff);

    void lockValidTokens(UUID familyId);
}
