package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.UrlStatsResponse;
import com.urlshortener.backend.application.service.AnalyticsService;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/urls")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/{code}/stats")
    public ResponseEntity<UrlStatsResponse> getUrlStats(@PathVariable String code, Principal principal) {
        String email = principal.getName();
        UrlStatsResponse response = analyticsService.getUrlStats(code, email);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
