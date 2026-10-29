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

    @Test
    void password_shouldBeRejected_whenCombiningMarksComposeToFourCodePoints() {
        String password = "é".repeat(4); // éééé：e＋組合重音符，NFKC 後合成 4 個 code point
        assertThat(password.codePointCount(0, password.length())).isEqualTo(8); // 前提：驗原始字串就會放行

        Set<ConstraintViolation<RegisterRequest>> violations =
                validator.validateProperty(new RegisterRequest("a@example.com", password), "password");

        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("password must be at least 8 characters");
    }

    @Test
    void password_shouldBeRejected_whenNfkcExpandsBeyond72Bytes() {
        String password = "ﷺ".repeat(8); // ﷺ：NFKC 後展開成 144 個 code point、264 bytes
        // 前提：原始字串兩條規則都會放行（只有 4 個會先被 @MinCodePoints 擋下，測不到 bytes）
        assertThat(password.codePointCount(0, password.length())).isEqualTo(8);
        assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(24);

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
}
