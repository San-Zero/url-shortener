package com.urlshortener.backend.application.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(@NotBlank String refreshToken) {

    @Override
    public String toString() {
        // record 預設的 toString 會印出 token 原文，被 log 到就等於交出登入狀態
        return "RefreshRequest[refreshToken=***]";
    }
}
