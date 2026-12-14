package com.urlshortener.backend.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {

    @Query(value = "SELECT nextval('urls_id_seq')", nativeQuery = true)
    long nextId();

    Optional<UrlEntity> findByShortCode(String shortCode);

    Optional<UrlEntity> findByCustomAlias(String customAlias);

    Page<UrlEntity> findByUserId(Long userId, Pageable pageable);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}
