package com.urlshortener.backend.application.dto;

import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UrlStatsResponse {

    private long totalClicks;
    private List<DailyClicks> dailyClicks;

    @Getter
    @AllArgsConstructor
    public static class DailyClicks {

        private LocalDate date;
        private Long clicks;
    }
}
