package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import com.urlshortener.backend.infrastructure.persistence.UserEntity;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Transactional
public class UserEmailUniquenessIntegrationTest extends IntegrationTestBase {

    @Autowired
    SpringDataUserRepository repository;

    @Test
    void dbRejectsEmailDifferingOnlyInCase() {
        repository.save(user("alice@example.com"));

        DataIntegrityViolationException ex =
                assertThrows(DataIntegrityViolationException.class, () -> repository.save(user("Alice@Example.com")));
        assertThat(ex.getMessage()).contains("uq_users_email_lower");
    }

    private static UserEntity user(String email) {
        return UserEntity.builder()
                .email(email)
                .passwordHash("hash")
                .createdAt(ZonedDateTime.now())
                .build();
    }
}
