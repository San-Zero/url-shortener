package com.urlshortener.backend.domain.model;

import java.time.ZonedDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefreshToken {

    private Long id;
    private String tokenHash;
    private Long userId;
    private UUID familyId;
    private ZonedDateTime expiresAt;
    private ZonedDateTime usedAt;
    private ZonedDateTime revokedAt;
    private ZonedDateTime createdAt;
}
