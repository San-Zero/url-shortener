package com.urlshortener.backend.domain.exception;

public class AnonymousQuotaExhaustedException extends RuntimeException {

    public AnonymousQuotaExhaustedException(String message) {
        super(message);
    }
}
