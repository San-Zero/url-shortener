package com.urlshortener.backend.domain.port;

import com.urlshortener.backend.domain.model.User;
import java.util.Optional;

public interface UserRepository {
    User save(User user);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
