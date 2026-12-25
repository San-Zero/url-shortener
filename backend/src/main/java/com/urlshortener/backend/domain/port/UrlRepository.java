package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.PageResult;
import com.urlshortener.backend.domain.model.Url;
import java.time.ZonedDateTime;
import java.util.Optional;

public interface UrlRepository {

    long nextId();

    Url save(Url url);

    Optional<Url> findByShortCode(String shortCode);

    Optional<Url> findByCustomAlias(String customAlias);

    PageResult<Url> findByUserId(Long userId, PageQuery query);

    Optional<ZonedDateTime> findCreatedAtOfNthNewest(Long userId, int n);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}
