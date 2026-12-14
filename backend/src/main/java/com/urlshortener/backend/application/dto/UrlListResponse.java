package com.urlshortener.backend.application.dto;

import java.util.List;

public record UrlListResponse(List<UrlSummary> items, int page, int size, long total, int totalPages) {}
