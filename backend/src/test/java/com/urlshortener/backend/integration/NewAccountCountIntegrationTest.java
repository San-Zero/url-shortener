package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class NewAccountCountIntegrationTest extends IntegrationTestBase {
    private static final ZonedDateTime SINCE = ZonedDateTime.parse("2100-01-01T00:00:00Z");

    @Autowired
    UserRepository userRepository;

    @Test
    void countByCreatedAfter_shouldCountOnlyAccountsCreatedAfterSince() {
        saveUser("new-account-1@example.com", SINCE.minusSeconds(1));
        saveUser("new-account-2@example.com", SINCE);
        saveUser("new-account-3@example.com", SINCE.plusSeconds(1));
        saveUser("new-account-4@example.com", SINCE.plusHours(1));

        long count = userRepository.countByCreatedAfter(SINCE);

        assertThat(count).isEqualTo(2L);
    }

    private Long saveUser(String email, ZonedDateTime createdAt) {
        return userRepository
                .save(User.builder()
                        .email(email)
                        .passwordHash("not-a-real-hash")
                        .createdAt(createdAt)
                        .build())
                .getId();
    }
}
