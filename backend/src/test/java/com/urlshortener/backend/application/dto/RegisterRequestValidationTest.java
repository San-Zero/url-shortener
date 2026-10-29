package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class RegisterRequestValidationTest {

    private static Validator validator;

    @BeforeEach
    public void setUp() {
        try (ValidatorFactory f = Validation.buildDefaultValidatorFactory()) {
            validator = f.getValidator();
        }
    }

    @Test
    void password_shouldBeRejected_whenSevenEmojiDespiteFourteenChars() {
        String password = "😀".repeat(7);
        assertThat(password).hasSize(14); // 前提：修前的 @Size(min = 8) 會放行
        assertThat(password.codePointCount(0, password.length())).isEqualTo(7);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 8 characters");
    }

    @Test
    void password_shouldBeRejected_whenFamilyEmojiHasEightCharsButFiveCodePoints() {
        String password = String.join("‍", "👨", "👩", "👧"); // 👨‍👩‍👧：ZWJ 看不見，用 join 寫出結構
        assertThat(password).hasSize(8); // 前提：修前的 @Size(min = 8) 會放行
        assertThat(password.codePointCount(0, password.length())).isEqualTo(5);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 8 characters");
    }

    @Test
    void password_shouldBeAccepted_whenExactlyEightEmoji() {
        String password = "😀".repeat(8);
        assertThat(password.codePointCount(0, password.length())).isEqualTo(8);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations).isEmpty(); // 剛好 8 要放行：防 `>` 這類差一錯誤
    }
}
