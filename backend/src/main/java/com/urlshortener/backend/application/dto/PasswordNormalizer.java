package com.urlshortener.backend.application.dto;

import java.text.Normalizer;

final class PasswordNormalizer {

    private PasswordNormalizer() {}

    static String normalize(String password) {
        // 交給 @NotBlank; 在這裡 NPE 會被 Jackson 包成 400 unreadable-body、少了 errors
        if (password == null) {
            return null;
        }
        // NFKC （NIST SP800-63B）： 全形等相容字也統一。 改成別的形式, 既有的 hash 會全部對不上
        return Normalizer.normalize(password, Normalizer.Form.NFKC);
    }
}
