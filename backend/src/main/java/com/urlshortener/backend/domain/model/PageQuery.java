package com.urlshortener.backend.domain.model;

public record PageQuery(int page, int size, SortField sort, SortDirection direction) {}
