package com.urlshortener.backend.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @Email String email, @NotBlank String password) {

    public LoginRequest {
        // 建構時就正規化: 驗證讀的是欄位, 必須跟 BCrypt 收到的是同一份(P3.6-06)
        password = PasswordNormalizer.normalize(password);
    }

    @Override
    public String toString() {
        // record 預設的 toString 會印出明文密碼，被 log 到就外洩；email 是個資，同樣不印（P3-04）
        return "LoginRequest[email=***, password=***]";
    }
}
