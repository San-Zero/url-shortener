package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRepositoryIntegrationTest extends IntegrationTestBase {

    private static final ZonedDateTime NOW = ZonedDateTime.parse("2026-11-21T00:00:00Z");

    @Autowired
    UserRepository userRepository;

    @Test
    void save_shouldKeepSuspendedAt_whenUserIsReadBack() {
        userRepository.save(User.builder()
                .email("suspended-roundtrip@example.com")
                .passwordHash("not-real-hash")
                .createdAt(NOW.minusDays(1))
                .suspendedAt(NOW)
                .build());
        User user =
                userRepository.findByEmail("suspended-roundtrip@example.com").orElseThrow();

        assertThat(user.getSuspendedAt()).isNotNull();
        assertThat(user.getSuspendedAt().toInstant()).isEqualTo(NOW.toInstant());
        assertThat(user.isSuspended()).isTrue();
    }
}
