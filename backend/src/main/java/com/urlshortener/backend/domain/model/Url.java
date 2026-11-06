package com.urlshortener.backend.domain.model;

import java.time.ZonedDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Url {

    private Long id;
    private String shortCode;
    private String originalUrl;
    private String customAlias;
    private Long userId;
    private ZonedDateTime createdAt;
    private ZonedDateTime expiresAt;

    @Builder.Default
    private boolean isActive = true;

    public boolean isExpired() {
        return expiresAt != null && ZonedDateTime.now().isAfter(expiresAt);
    }

    public boolean isAvailable() {
        return isActive && !isExpired();
    }

    public void deactivate() {
        this.isActive = false;
    }

    public boolean isOwnedBy(Long userId) {
        return userId != null && userId.equals(this.userId);
    }
}
