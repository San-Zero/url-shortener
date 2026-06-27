package com.urlshortener.backend.application.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CreateUrlResponse {
    private String shortCode;
    private String originalUrl;
    private String customAlias;
}