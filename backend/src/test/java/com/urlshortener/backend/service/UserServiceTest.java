package com.urlshortener.backend.service;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.DuplicateEmailException;
import com.urlshortener.backend.domain.exception.InvalidCredentialsException;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.ZonedDateTime;
import java.util.Optional;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @InjectMocks
    UserService userService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void register_success() {
        RegisterRequest req = new RegisterRequest("test@test.com", "password123");
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed_pw");
        when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            return User.builder()
                    .id(1L)
                    .email(u.getEmail())
                    .passwordHash(u.getPasswordHash())
                    .createdAt(u.getCreatedAt())
                    .build();
        });

        User user = userService.register(req);

        assertThat(user.getId()).isEqualTo(1L);
        assertThat(user.getEmail()).isEqualTo("test@test.com");
        assertThat(user.getPasswordHash()).isEqualTo("hashed_pw");
    }

    @Test
    void register_duplicateEmail_throws() {
        RegisterRequest req = new RegisterRequest("test@test.com", "password123");
        when(userRepository.existsByEmail("test@test.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> userService.register(req));
    }

    @Test
    void login_wrongPassword_throws() {
        User stored = User.builder()
                .id(1L)
                .email("test@test.com")
                .passwordHash("hashed_pw")
                .createdAt(ZonedDateTime.now())
                .build();

        LoginRequest req = new LoginRequest("test@test.com", "wrong_password");

        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(stored));
        when(passwordEncoder.matches("wrong_password", "hashed_pw")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> userService.login(req));
    }
}