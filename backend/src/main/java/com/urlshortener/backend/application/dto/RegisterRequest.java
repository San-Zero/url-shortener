package com.urlshortener.backend.application.dto;

import com.urlshortener.backend.application.dto.validation.BcryptPassword;
import com.urlshortener.backend.application.dto.validation.MinCodePoints;
import com.urlshortener.backend.application.dto.validation.NotCommonPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank
        @Email
        // 對齊 VARCHAR(255)：@Email 最長放行 320 字元，過長的會在 INSERT 失敗、被誤標成 409（P3.5-04）
        @Size(max = 255)
        String email,

        @NotBlank @BcryptPassword @MinCodePoints(15) @NotCommonPassword
        String password) {

    public RegisterRequest {
        // 建構時就正規化：驗證讀的是欄位, 必須跟 BCrypt 收到的是同一份(P3.6-06)
        password = PasswordNormalizer.normalize(password);
    }

    @Override
    public String toString() {
        // record 預設的 toString 會印出明文密碼，被 log 到就外洩；email 是個資，同樣不印（P3-04）
        return "RegisterRequest[email=***, password=***]";
    }
}
