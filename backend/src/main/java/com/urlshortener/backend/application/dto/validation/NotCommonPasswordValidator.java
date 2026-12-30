package com.urlshortener.backend.application.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

public class NotCommonPasswordValidator implements ConstraintValidator<NotCommonPassword, String> {

    private Set<String> commonPassword;

    @Override
    public void initialize(NotCommonPassword annotation) {
        String passwordText;
        try {
            passwordText = new ClassPathResource("common-passwords.txt").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        this.commonPassword = passwordText.lines().collect(Collectors.toSet());
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // null 交給 @NotBlank 處理
        }

        return !commonPassword.contains(value.toLowerCase(Locale.ROOT));
    }
}
