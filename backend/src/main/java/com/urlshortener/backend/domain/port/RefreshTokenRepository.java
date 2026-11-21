package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.RefreshToken;
import java.time.ZonedDateTime;
import java.util.Optional;

public interface RefreshTokenRepository {
    RefreshToken save(RefreshToken refreshToken);

    int markUsed(String tokenHash, ZonedDateTime now);

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
