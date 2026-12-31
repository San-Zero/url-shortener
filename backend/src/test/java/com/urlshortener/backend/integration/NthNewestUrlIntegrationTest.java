package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class NthNewestUrlIntegrationTest extends IntegrationTestBase {
    private static final ZonedDateTime NOW = ZonedDateTime.parse("2026-12-25T00:00:00Z");

    @Autowired
    UserRepository userRepository;

    @Autowired
    UrlRepository urlRepository;

    private Long ownerId;

    @BeforeEach
    void setUp() {
        ownerId = saveUser("url-owner@example.com");
        Long otherId = saveUser("url-other@example.com");

        saveUrl(ownerId, NOW.minusHours(4));
        saveUrl(ownerId, NOW.minusHours(3));
        saveUrl(otherId, NOW);
        saveUrl(ownerId, NOW.minusHours(2));
        saveUrl(ownerId, NOW.minusHours(1));
    }

    @Test
    void findCreatedAtOfNthNewest_shouldReturnItsCreatedAt() {
        Optional<ZonedDateTime> nthNewest = urlRepository.findCreatedAtOfNthNewest(ownerId, 3);

        assertThat(nthNewest).isPresent();
        assertThat(nthNewest.get().toInstant()).isEqualTo(NOW.minusHours(3).toInstant());
    }

    @Test
    void findCreatedAtOfNthNewest_shouldBeEmpty_whenUserHasFewerLinks() {
        Optional<ZonedDateTime> nthNewest = urlRepository.findCreatedAtOfNthNewest(ownerId, 5);

        assertThat(nthNewest).isNotPresent();
    }

    private Long saveUser(String email) {
        return userRepository
                .save(User.builder()
                        .email(email)
                        .passwordHash("not-a-real-hash")
                        .createdAt(NOW)
                        .build())
                .getId();
    }

    // id 一律向 sequence 取號（不自己指定），否則 sequence 之後會撞到這些 id
    private Long saveUrl(Long userId, ZonedDateTime createdAt) {
        long id = urlRepository.nextId();
        urlRepository.save(Url.builder()
                .id(id)
                .shortCode("url" + id)
                .originalUrl("https://example.com/" + id)
                .userId(userId)
                .createdAt(createdAt)
                .build());
        return id;
    }
}
