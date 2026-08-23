package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class CreateUrlRequestValidationTest {

    private static Validator validator;

    @BeforeEach
    public void setUp() {
        try (ValidatorFactory f = Validation.buildDefaultValidatorFactory()) {
            validator = f.getValidator();
        }
    }

    @Test
    public void rejectsFileScheme() {
        CreateUrlRequest request = new CreateUrlRequest("file:///etc/passwd", null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);
        assertThat(violations).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://ftp.gnu.org/x", "http:evil", "notaurl", "javascript:alert(1)"})
    public void shouldRejectInvalidUrl(String url) {
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);
        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);
        assertThat(violations).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://www.google.com", "https://www.google.com", "HTTP://example.com"})
    public void shouldAcceptValidUrl(String url) {
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);
        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);
        assertThat(violations).isEmpty();
    }
}
