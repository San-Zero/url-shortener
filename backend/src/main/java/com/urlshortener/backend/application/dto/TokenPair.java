package com.urlshortener.backend.application.dto;

import java.time.Duration;

public record TokenPair(String accessToken, String refreshToken, Duration refreshTokenExpiresIn) {

    @Override
    public String toString() {
        // record 預設的 toString 會印出 token 原文，被 log 到就能直接拿去 /refresh 用
        return "TokenPair[accessToken=***, refreshToken=***, refreshTokenExpiresIn=" + refreshTokenExpiresIn + "]";
    }
}
