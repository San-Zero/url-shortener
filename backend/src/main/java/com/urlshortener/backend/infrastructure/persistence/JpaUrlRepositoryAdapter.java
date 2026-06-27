package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaUrlRepositoryAdapter implements UrlRepository {

    private final SpringDataUrlRepository springDataUrlRepository;

    @Override
    public Url save(Url url) {
        UrlEntity entity = toEntity(url);
        UrlEntity saved = springDataUrlRepository.save(entity);

        return toDomain(saved);
    }

    @Override
    public Optional<Url> findByShortCode(String shortCode) {
        return springDataUrlRepository.findByShortCode(shortCode).map(this::toDomain);
    }

    @Override
    public List<Url> findAllByUserId(Long userId) {
        return springDataUrlRepository.findAllByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByShortCode(String shortCode) {
        return springDataUrlRepository.existsByShortCode(shortCode);
    }

    private UrlEntity toEntity(Url url) {
        return UrlEntity.builder()
                .id(url.getId())
                .shortCode(url.getShortCode())
                .originalUrl(url.getOriginalUrl())
                .customAlias(url.getCustomAlias())
                .userId(url.getUserId())
                .createdAt(url.getCreatedAt())
                .expiresAt(url.getExpiresAt())
                .isActive(url.isActive())
                .build();
    }

    private Url toDomain(UrlEntity entity) {
        return Url.builder()
                .id(entity.getId())
                .shortCode(entity.getShortCode())
                .originalUrl(entity.getOriginalUrl())
                .customAlias(entity.getCustomAlias())
                .userId(entity.getUserId())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .isActive(entity.isActive())
                .build();
    }
}