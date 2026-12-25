package com.urlshortener.backend.domain.exception;

import java.time.Duration;

public class DailyLinkLimitReachedException extends RuntimeException {

    private final Duration retryAfter;

    public DailyLinkLimitReachedException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
