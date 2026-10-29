package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class BcryptPasswordValidator implements ConstraintValidator<BcryptPassword, String> {

    private static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // BCrypt 只吃 72 bytes；超過時 encode 丟 IllegalArgumentException，經 catch-all 變成 500（P3.6-01）
        if (value == null) {
            return true; // null 交給 @NotBlank 處理，同 @SafeUrl
        }
        return value.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
