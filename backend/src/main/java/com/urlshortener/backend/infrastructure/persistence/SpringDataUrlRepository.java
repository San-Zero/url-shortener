package com.urlshortener.backend.infrastructure.persistence;

import java.time.ZonedDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataUrlRepository extends JpaRepository<UrlEntity, Long> {

    @Query(value = "SELECT nextval('urls_id_seq')", nativeQuery = true)
    long nextId();

    Optional<UrlEntity> findByShortCode(String shortCode);

    Optional<UrlEntity> findByCustomAlias(String customAlias);

    Page<UrlEntity> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT u.createdAt FROM UrlEntity u WHERE u.userId = :userId ORDER BY u.id DESC LIMIT 1 OFFSET :skip")
    Optional<ZonedDateTime> findCreatedAtOfNthNewest(@Param("userId") Long userId, @Param("skip") int skip);

    boolean existsByShortCode(String shortCode);

    boolean existsByCustomAlias(String customAlias);
}
