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
public class ClickEvent {

    private Long id;
    private Long urlId;
    private ZonedDateTime clickedAt;
    private String ipAddress;
    private String userAgent;
    private String country;
}
