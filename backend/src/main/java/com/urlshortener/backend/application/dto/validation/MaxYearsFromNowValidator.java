package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

public class MaxYearsFromNowValidator implements ConstraintValidator<MaxYearsFromNow, ZonedDateTime> {

    private int years;

    @Override
    public void initialize(MaxYearsFromNow annotation) {
        this.years = annotation.value();
    }

    @Override
    public boolean isValid(ZonedDateTime value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // null 是「永不過期」
        }

        Instant now = context.getClockProvider().getClock().instant();
        // 預設 ClockProvider 的時區是 JVM 預設時區；日曆年要在 UTC 算，各台機器結果才一致
        ZonedDateTime limit = now.atZone(ZoneOffset.UTC).plusYears(years);

        return !value.isAfter(limit);
    }
}
