package com.urlshortener.backend.domain.exception;

public class UrlDeactivatedException extends RuntimeException {
    public UrlDeactivatedException(String message) {
        super(message);
    }
}
