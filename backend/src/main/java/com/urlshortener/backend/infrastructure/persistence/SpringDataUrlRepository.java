package com.urlshortener.backend.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {

    @Query(value = "SELECT nextval('urls_id_seq')", nativeQuery = true)
    long nextId();

    Optional<UrlEntity> findByShortCode(String shortCode);

    Optional<UrlEntity> findByCustomAlias(String customAlias);

    List<UrlEntity> findAllByUserId(Long userId);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}
