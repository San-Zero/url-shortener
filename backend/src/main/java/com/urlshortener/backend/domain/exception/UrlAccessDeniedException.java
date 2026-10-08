package com.urlshortener.backend.domain.exception;

public class UrlAccessDeniedException extends RuntimeException {

    public UrlAccessDeniedException(String message) {
        super(message);
    }
}
