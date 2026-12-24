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
public class User {

    private Long id;
    private String email;
    private String passwordHash;
    private ZonedDateTime createdAt;
    private ZonedDateTime suspendedAt;

    public boolean isSuspended() {
        return suspendedAt != null;
    }
}
