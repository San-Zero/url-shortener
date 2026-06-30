package com.urlshortener.backend.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {

    Optional<UrlEntity> findByShortCode(String shortCode);

    Optional<UrlEntity> findByCustomAlias(String customAlias);

    List<UrlEntity> findAllByUserId(Long userId);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}