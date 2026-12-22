package com.urlshortener.backend.infrastructure.security;

public final class RefreshTokenCookie {
    // AuthController 用這個名字讀寫 refresh cookie，RateLimitFilter 用它判斷 refresh 要不要扣令牌。
    // 兩邊不是同一個名字時，filter 永遠讀不到 cookie，每個 refresh 都不受限流，而且沒有測試會紅。
    public static final String NAME = "__Host-refresh_token";

    private RefreshTokenCookie() {}
}
