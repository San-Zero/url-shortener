package com.urlshortener.backend.application.dto;

import com.urlshortener.backend.domain.model.Url;
import java.time.ZonedDateTime;

public record UrlSummary(
        String shortCode,
        String originalUrl,
        String customAlias,
        ZonedDateTime createdAt,
        ZonedDateTime expiresAt,
        boolean active) {
    public static UrlSummary from(Url url) {
        return new UrlSummary(
                url.getShortCode(),
                url.getOriginalUrl(),
                url.getCustomAlias(),
                url.getCreatedAt(),
                url.getExpiresAt(),
                url.isActive());
    }
}
