package com.urlshortener.backend.domain.exception;

/**
 * 登入時密碼正確、帳號卻被停權時丟：會轉成 403，message 會成為回應的 detail。
 * 只能在密碼比對成功之後丟，否則隨便打密碼就能查出 email 有註冊、被停權。
 */
public class AccountSuspendedException extends RuntimeException {

    public AccountSuspendedException(String message) {
        super(message);
    }
}
