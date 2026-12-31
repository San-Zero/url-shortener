package com.urlshortener.backend.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class RegisterRequestValidationTest {

    private static Validator validator;

    @BeforeEach
    public void setUp() {
        try (ValidatorFactory f = Validation.buildDefaultValidatorFactory()) {
            validator = f.getValidator();
        }
    }

    @Test
    void password_shouldBeRejected_whenFourteenEmojiDespiteTwentyEightChars() {
        String password = "😀".repeat(14);
        assertThat(password).hasSize(28); // 前提：用 length() 數就會放行
        assertThat(password.codePointCount(0, password.length())).isEqualTo(14);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 15 characters");
    }

    @Test
    void password_shouldBeRejected_whenTwoFamilyEmojiHaveSixteenCharsButTenCodePoints() {
        String password = String.join("‍", "👨", "👩", "👧").repeat(2); // 👨‍👩‍👧：ZWJ 看不見，用 join 寫出結構
        assertThat(password).hasSize(16); // 前提：用 length() 數就會放行
        assertThat(password.codePointCount(0, password.length())).isEqualTo(10);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 15 characters");
    }

    @Test
    void password_shouldBeAccepted_whenExactlyFifteenEmoji() {
        String password = "😀".repeat(15);
        assertThat(password.codePointCount(0, password.length())).isEqualTo(15);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations).isEmpty(); // 剛好 15 要放行：防 `>` 這類差一錯誤
    }

    @Test
    void password_shouldBeRejected_whenCombiningMarksComposeToFourteenCodePoints() {
        String password = "é".repeat(14); // e＋組合重音符，NFKC 後合成 14 個 code point
        assertThat(password.codePointCount(0, password.length())).isEqualTo(28); // 前提：驗原始字串就會放行

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 15 characters");
    }

    @Test
    void password_shouldBeRejected_whenNfkcExpandsBeyond72Bytes() {
        String password = "ﷺ".repeat(15); // ﷺ：NFKC 後展開成 270 個 code point、495 bytes
        // 前提：原始字串兩條規則都會放行（只有 14 個會先被 @MinCodePoints 擋下，測不到 bytes）
        assertThat(password.codePointCount(0, password.length())).isEqualTo(15);
        assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(45);

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly(
                        "password must be at most 72 bytes in UTF-8 (e.g. 72 English letters or digits, or 24 Chinese characters)");
    }

    @Test
    void password_shouldBeRejectedAsBlank_whenNull() {
        // 建構本身不能丟例外：正規化碰到 null 要原樣回傳，交給 @NotBlank
        RegisterRequest request = new RegisterRequest("a@example.com", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validateProperty(request, "password");

        assertThat(violations).extracting(ConstraintViolation::getMessage).containsExactly("must not be blank");
    }

    @ParameterizedTest
    @ValueSource(strings = {"passwordpassword", "PasswordPassword"})
    void password_shouldBeRejected_whenCommonIgnoringCase(String password) {
        RegisterRequest request = new RegisterRequest("a@example.com", password);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validateProperty(request, "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password is too common; choose one that is harder to guess");
    }
}
