package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.RedirectTarget;
import com.urlshortener.backend.domain.model.Url;
import java.util.Optional;

public interface UrlCache {
    Optional<RedirectTarget> get(String code);

    void set(String code, Url url);

    void evict(Url url);
}
