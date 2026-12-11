package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.PageResult;
import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class UrlPagingIntegrationTest extends IntegrationTestBase {
    private static final ZonedDateTime NOW = ZonedDateTime.parse("2026-12-11T00:00:00Z");

    @Autowired
    UrlRepository urlRepository; // 測 port：一次涵蓋 SQL、排序對應、轉成 domain 三段

    @Autowired
    UserRepository userRepository;

    private Long ownerId;
    private Long first;
    private Long second;
    private Long third;

    @BeforeEach
    void setUp() {
        ownerId = saveUser("paging-owner@example.com");
        Long otherId = saveUser("paging-other@example.com");
        first = saveUrl(ownerId);
        second = saveUrl(ownerId);
        saveUrl(otherId); // 夾在中間：漏了 WHERE user_id 的話，它會出現在結果裡
        third = saveUrl(ownerId);
    }

    @Test
    void findByUserId_shouldReturnNewestFirst_withTotal_whenDesc() {
        PageResult<Url> page =
                urlRepository.findByUserId(ownerId, new PageQuery(0, 2, SortField.CREATED, SortDirection.DESC));

        assertThat(page.items()).extracting(Url::getId).containsExactly(third, second);
        assertThat(page.total()).isEqualTo(3);
    }

    @Test
    void findByUserId_shouldReturnTheRest_onTheSecondPage() {
        PageResult<Url> page =
                urlRepository.findByUserId(ownerId, new PageQuery(1, 2, SortField.CREATED, SortDirection.DESC));

        assertThat(page.items()).extracting(Url::getId).containsExactly(first);
        assertThat(page.total()).isEqualTo(3);
    }

    @Test
    void findByUserId_shouldReturnOldestFirst_whenAsc() {
        PageResult<Url> page =
                urlRepository.findByUserId(ownerId, new PageQuery(0, 2, SortField.CREATED, SortDirection.ASC));

        assertThat(page.items()).extracting(Url::getId).containsExactly(first, second);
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
    private Long saveUrl(Long userId) {
        long id = urlRepository.nextId();
        urlRepository.save(Url.builder()
                .id(id)
                .shortCode("pg" + id)
                .originalUrl("https://example.com/" + id)
                .userId(userId)
                .createdAt(NOW)
                .build());
        return id;
    }
}
