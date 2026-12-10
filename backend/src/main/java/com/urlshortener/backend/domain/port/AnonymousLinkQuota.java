package com.urlshortener.backend.domain.port;

public interface AnonymousLinkQuota {

    // true：放行並扣掉一個額度；false：額度用完，呼叫端要拒絕
    boolean tryAcquire();
}
