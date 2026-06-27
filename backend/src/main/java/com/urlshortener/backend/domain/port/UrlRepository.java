package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.Url;

import java.util.List;
import java.util.Optional;

public interface UrlRepository {

    Url save(Url url);

    Optional<Url> findByShortCode(String shortCode);

    List<Url> findAllByUserId(Long userId);

    boolean existsByShortCode(String shortCode);
}