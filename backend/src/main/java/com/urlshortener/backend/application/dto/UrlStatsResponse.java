package com.urlshortener.backend.application.dto;

import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UrlStatsResponse {

    private long allTimeClicks;
    private Daily daily;

    @Getter
    @AllArgsConstructor
    public static class Daily {

        private String timezone;
        private List<Bucket> buckets;
    }

    @Getter
    @AllArgsConstructor
    public static class Bucket {

        private LocalDate date;
        private long clicks;
    }
}
