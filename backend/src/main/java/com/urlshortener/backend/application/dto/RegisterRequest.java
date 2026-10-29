package com.urlshortener.backend.application.dto;

import com.urlshortener.backend.application.dto.validation.BcryptPassword;
import com.urlshortener.backend.application.dto.validation.MinCodePoints;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {
    @NotBlank
    @Email
    // 對齊 VARCHAR(255)：@Email 最長放行 320 字元，過長的會在 INSERT 失敗、被誤標成 409（P3.5-04）
    @Size(max = 255)
    private String email;

    @NotBlank
    @BcryptPassword
    @MinCodePoints(8)
    private String password;
}
