package com.urlshortener.backend.domain.exception;

/**
 * 只在「token 驗證通過、帳號卻已經不在」時丟：GlobalExceptionHandler 會把它轉成和 token 過期一模一樣的 401。
 * 其他「找不到使用者」的情況（例如日後的管理功能應該回 404）不要重用它，另外開一個例外。
 */
public class AuthenticatedUserNotFoundException extends RuntimeException {
    public AuthenticatedUserNotFoundException(String message) {
        super(message);
    }
}
