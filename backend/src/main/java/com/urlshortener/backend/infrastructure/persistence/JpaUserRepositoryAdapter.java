package com.urlshortener.backend.infrastructure.persistence;

import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class JpaUserRepositoryAdapter implements UserRepository {
    private final SpringDataUserRepository userRepository;

    public JpaUserRepositoryAdapter(SpringDataUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public User save(User user) {
        UserEntity entity = UserEntity.builder()
                .id(user.getId())
                .email(user.getEmail())
                .passwordHash(user.getPasswordHash())
                .createdAt(user.getCreatedAt())
                .suspendedAt(user.getSuspendedAt())
                .build();
        // 必須 flush（P3.5-04）：UNIQUE 違反要在這裡就丟出，UserService.register 的 catch 才接得到。
        // 改回 save 現在碰巧沒事（IDENTITY 會立刻 INSERT），但換 id 策略後 INSERT 延到 commit → 500。單元測試測不到。
        UserEntity saved = userRepository.saveAndFlush(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email).map(this::toDomain);
    }

    @Override
    public Optional<User> findById(Long id) {
        return userRepository.findById(id).map(this::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public void lockById(Long id) {
        userRepository.lockById(id);
    }

    @Override
    public long countByCreatedAfter(ZonedDateTime since) {
        return userRepository.countByCreatedAtAfter(since);
    }

    private User toDomain(UserEntity userEntity) {
        return User.builder()
                .id(userEntity.getId())
                .email(userEntity.getEmail())
                .passwordHash(userEntity.getPasswordHash())
                .createdAt(userEntity.getCreatedAt())
                .suspendedAt(userEntity.getSuspendedAt())
                .build();
    }
}
