package com.urlshortener.backend.domain.exception;

public class RegistrationQuotaExhaustedException extends RuntimeException {

    public RegistrationQuotaExhaustedException(String message) {
        super(message);
    }
}
