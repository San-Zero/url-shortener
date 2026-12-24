package com.urlshortener.backend.domain.exception;

/**
 * token 驗證通過、帳號卻被停權時丟：GlobalExceptionHandler 會把它轉成和 token 過期一模一樣的 401。
 * 登入時不要用它（那裡要說明原因、回 403），用 {@link AccountSuspendedException}。
 */
public class AuthenticatedUserSuspendedException extends RuntimeException {

    public AuthenticatedUserSuspendedException(String message) {
        super(message);
    }
}
