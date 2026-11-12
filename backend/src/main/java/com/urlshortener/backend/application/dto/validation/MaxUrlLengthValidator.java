package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.net.URI;
import java.net.URISyntaxException;

public class MaxUrlLengthValidator implements ConstraintValidator<MaxUrlLength, String> {

    private int max;

    @Override
    public void initialize(MaxUrlLength annotation) {
        this.max = annotation.value();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // null 交給 @NotBlank 處理
        }

        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            return true; // URI格式錯誤的驗證交給 @SafeUrl 處理
        }

        return uri.toASCIIString().length() <= max; // percent-encoding 後的長度
    }
}
