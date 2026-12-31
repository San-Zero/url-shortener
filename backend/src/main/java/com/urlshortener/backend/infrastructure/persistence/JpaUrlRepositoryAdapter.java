package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.PageResult;
import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import java.time.ZonedDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JpaUrlRepositoryAdapter implements UrlRepository {

    private final SpringDataUrlRepository springDataUrlRepository;

    @Override
    public long nextId() {
        return springDataUrlRepository.nextId();
    }

    @Override
    public Url save(Url url) {
        UrlEntity entity = toEntity(url);
        UrlEntity saved = springDataUrlRepository.saveAndFlush(entity);

        return toDomain(saved);
    }

    @Override
    public Optional<Url> findByShortCode(String shortCode) {
        return springDataUrlRepository.findByShortCode(shortCode).map(this::toDomain);
    }

    @Override
    public Optional<Url> findByCustomAlias(String customAlias) {
        return springDataUrlRepository.findByCustomAlias(customAlias).map(this::toDomain);
    }

    @Override
    public PageResult<Url> findByUserId(Long userId, PageQuery query) {
        Sort sort = Sort.by(toDirection(query.direction()), toProperty(query.sort()));
        Page<UrlEntity> page =
                springDataUrlRepository.findByUserId(userId, PageRequest.of(query.page(), query.size(), sort));
        return new PageResult<>(page.getContent().stream().map(this::toDomain).toList(), page.getTotalElements());
    }

    @Override
    public Optional<ZonedDateTime> findCreatedAtOfNthNewest(Long userId, int n) {
        return springDataUrlRepository.findCreatedAtOfNthNewest(userId, n - 1);
    }

    @Override
    public boolean existsByShortCode(String shortCode) {
        return springDataUrlRepository.existsByShortCode(shortCode);
    }

    @Override
    public boolean existsByCustomAlias(String customAlias) {
        return springDataUrlRepository.existsByCustomAlias(customAlias);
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

    // 沒有 default：SortField 加了新值，這裡就編譯不過
    private static String toProperty(SortField field) {
        return switch (field) {
            case CREATED -> "id"; // entity 的 Java 欄位名
        };
    }

    private static Sort.Direction toDirection(SortDirection direction) {
        return switch (direction) {
            case ASC -> Sort.Direction.ASC;
            case DESC -> Sort.Direction.DESC;
        };
    }
}
