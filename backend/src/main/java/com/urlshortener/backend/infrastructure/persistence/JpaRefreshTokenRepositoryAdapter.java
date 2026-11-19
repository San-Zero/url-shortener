package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.RefreshToken;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import org.springframework.stereotype.Repository;

@Repository
public class JpaRefreshTokenRepositoryAdapter implements RefreshTokenRepository {
    private final SpringDataRefreshTokenRepository refreshTokenRepository;

    public JpaRefreshTokenRepositoryAdapter(SpringDataRefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public RefreshToken save(RefreshToken refreshToken) {
        RefreshTokenEntity entity = RefreshTokenEntity.builder()
                .tokenHash(refreshToken.getTokenHash())
                .userId(refreshToken.getUserId())
                .familyId(refreshToken.getFamilyId())
                .expiresAt(refreshToken.getExpiresAt())
                .usedAt(refreshToken.getUsedAt())
                .revokedAt(refreshToken.getRevokedAt())
                .createdAt(refreshToken.getCreatedAt())
                .build();

        RefreshTokenEntity saved = refreshTokenRepository.save(entity);

        return toDomain(saved);
    }

    private RefreshToken toDomain(RefreshTokenEntity entity) {
        return RefreshToken.builder()
                .id(entity.getId())
                .tokenHash(entity.getTokenHash())
                .userId(entity.getUserId())
                .familyId(entity.getFamilyId())
                .expiresAt(entity.getExpiresAt())
                .usedAt(entity.getUsedAt())
                .revokedAt(entity.getRevokedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
