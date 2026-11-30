package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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

    @Test
    public void shouldRejectUrlOverMaxLength() {
        // "https://example.com/" 是 20 個字元，20 + 2029 = 2049
        String url = "https://example.com/" + "a".repeat(2029);
        assertThat(url).hasSize(2049);
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("originalUrl must not exceed 2048 characters after percent-encoding");
    }

    @Test
    public void shouldAcceptUrlWithinMaxLength() {
        // "https://example.com/" 是 20 個字元，20 + 2028 = 2048
        String url = "https://example.com/" + "a".repeat(2028);
        assertThat(url).hasSize(2048);
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    public void shouldRejectCjkUrlWhoseEncodedLengthExceedsLimit() {
        String url = "https://example.com/" + "中".repeat(226);
        assertThat(url).hasSize(246); // 前提：字元數遠小於 2048
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("originalUrl must not exceed 2048 characters after percent-encoding");
    }

    @Test
    public void shouldAcceptCjkUrlWhoseEncodedLengthIsWithinLimit() {
        String url = "https://example.com/" + "中".repeat(225);
        assertThat(url).hasSize(245); // 前提：字元數遠小於 2048
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    public void shouldRejectUrlWhenUrlFormatIsInvalid() {
        String url = "http://a b"; // 空格在 URL 中是無效的
        CreateUrlRequest request = new CreateUrlRequest(url, null, null);

        Set<ConstraintViolation<CreateUrlRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("originalUrl must be an http or https URL");
    }

    @Test
    public void shouldAcceptExpiresAtExactlyOneYearFromNow() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneId.of("UTC"));
        CreateUrlRequest request =
                new CreateUrlRequest("https://example.com", null, ZonedDateTime.parse("2027-11-28T00:00:00Z"));

        Set<ConstraintViolation<CreateUrlRequest>> violations =
                validatorAt(clock).validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    public void shouldRejectExpiresAtOneSecondAfterOneYearFromNow() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneId.of("UTC"));
        CreateUrlRequest request =
                new CreateUrlRequest("https://example.com", null, ZonedDateTime.parse("2027-11-28T00:00:01Z"));

        Set<ConstraintViolation<CreateUrlRequest>> violations =
                validatorAt(clock).validate(request);

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("expiresAt must be at most 1 year(s) from now");
    }

    @Test
    public void shouldComputeOneYearInUtc_evenWhenClockZoneIsNotUtc() {
        Clock clock = Clock.fixed(Instant.parse("2028-02-28T17:00:00Z"), ZoneId.of("Asia/Taipei"));
        CreateUrlRequest request =
                new CreateUrlRequest("https://example.com", null, ZonedDateTime.parse("2029-02-28T12:00:00Z"));

        Set<ConstraintViolation<CreateUrlRequest>> violations =
                validatorAt(clock).validate(request);

        assertThat(violations).isEmpty();
    }

    private static Validator validatorAt(Clock clock) {
        try (ValidatorFactory vf = Validation.byDefaultProvider()
                .configure()
                .clockProvider(() -> clock)
                .buildValidatorFactory()) {
            return vf.getValidator();
        }
    }
}
