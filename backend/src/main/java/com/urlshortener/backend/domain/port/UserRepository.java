package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.User;
import java.time.ZonedDateTime;
import java.util.Optional;

public interface UserRepository {
    User save(User user);

    Optional<User> findByEmail(String email);

    Optional<User> findById(Long id);

    boolean existsByEmail(String email);

    void lockById(Long id);

    long countByCreatedAfter(ZonedDateTime since);
}
