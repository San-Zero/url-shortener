package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class MinCodePointsValidator implements ConstraintValidator<MinCodePoints, String> {

    private int min;

    @Override
    public void initialize(MinCodePoints annotation) {
        this.min = annotation.value();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // null 交給 @NotBlank 處理
        }
        return value.codePointCount(0, value.length()) >= min;
    }
}
