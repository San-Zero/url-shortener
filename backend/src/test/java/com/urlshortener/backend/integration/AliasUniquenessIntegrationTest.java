package com.urlshortener.backend.integration;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import com.urlshortener.backend.infrastructure.persistence.UrlEntity;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

public class AliasUniquenessIntegrationTest extends IntegrationTestBase {

    @Autowired
    SpringDataUrlRepository repo;

    @BeforeEach
    void cleanup() {
        repo.deleteAll();
    }

    @Test
    void dbRejectsDuplicateCustomAlias() {
        repo.save(UrlEntity.builder()
                          .id(1L)
                          .shortCode("b")
                          .originalUrl("https://a.com")
                          .customAlias("promo")
                          .createdAt(ZonedDateTime.now())
                          .isActive(true)
                          .build());

        assertThrows(DataIntegrityViolationException.class, () -> {
            repo.save(UrlEntity.builder()
                              .id(2L)
                              .shortCode("c")
                              .originalUrl("https://b.com")
                              .customAlias("promo")
                              .createdAt(ZonedDateTime.now())
                              .isActive(true)
                              .build());
        });
    }
}