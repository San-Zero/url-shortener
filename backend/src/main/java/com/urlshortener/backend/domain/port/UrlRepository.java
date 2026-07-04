package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.Url;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;

public interface UrlRepository {


    long nextId();

    Url save(Url url);

    Optional<Url> findByShortCode(String shortCode);

    Optional<Url> findByCustomAlias(String customAlias);

    List<Url> findAllByUserId(Long userId);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}