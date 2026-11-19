package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.RefreshToken;

public interface RefreshTokenRepository {
    RefreshToken save(RefreshToken refreshToken);
}
