package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.config.RefreshTokenProperties;
import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.InvalidCredentialsException;
import com.urlshortener.backend.domain.model.RefreshToken;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.AccessTokenIssuer;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    UserService mockUserService;

    @Mock
    AccessTokenIssuer mockAccessTokenIssuer;

    @Mock
    RefreshTokenRepository mockRefreshTokenRepository;

    Clock clock;

    AuthService authService;

    @BeforeEach
    void setUp() {
        RefreshTokenProperties refreshTokenProperties = new RefreshTokenProperties(Duration.ofDays(7));
        clock = Clock.fixed(Instant.parse("2026-10-04T23:30:00Z"), ZoneId.of("Asia/Taipei"));
        authService = new AuthService(
                mockUserService, mockAccessTokenIssuer, mockRefreshTokenRepository, refreshTokenProperties, clock);
    }

    @Test
    void login_shouldReturnTokenPair() {
        LoginRequest req = new LoginRequest("test@test.com", "password123");
        User user = User.builder()
                .id(1L)
                .email(req.email())
                .passwordHash("hashed_pw")
                .build();

        when(mockUserService.login(req)).thenReturn(user);
        when(mockAccessTokenIssuer.issue(user)).thenReturn("access_token");

        TokenPair tokenPair = authService.login(req);

        assertThat(tokenPair.accessToken()).isEqualTo("access_token");
        assertThat(tokenPair.refreshToken()).matches("^[A-Za-z0-9_-]{43}$");
    }

    @Test
    void login_shouldStoreTokenHash() throws Exception { // sha256Hex throws a checked exception
        LoginRequest req = new LoginRequest("test@test.com", "password123");
        User user = User.builder()
                .id(1L)
                .email(req.email())
                .passwordHash("hashed_pw")
                .build();

        when(mockUserService.login(req)).thenReturn(user);
        when(mockAccessTokenIssuer.issue(user)).thenReturn("access_token");

        TokenPair tokenPair = authService.login(req);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(mockRefreshTokenRepository).save(captor.capture());

        RefreshToken saved = captor.getValue();
        assertThat(saved.getTokenHash()).isEqualTo(sha256Hex(tokenPair.refreshToken()));
        assertThat(saved.getTokenHash()).isNotEqualTo(tokenPair.refreshToken()); // 確認沒有存明文

        assertThat(saved.getUserId()).isEqualTo(1L);
        assertThat(saved.getFamilyId()).isNotNull();
        assertThat(saved.getExpiresAt().toInstant()).isEqualTo(Instant.parse("2026-10-11T23:30:00Z")); // 7 days later
        assertThat(saved.getCreatedAt().toInstant()).isEqualTo(Instant.parse("2026-10-04T23:30:00Z")); // fixed clock
        assertThat(saved.getUsedAt()).isNull();
        assertThat(saved.getRevokedAt()).isNull();
    }

    @Test
    void login_shouldReturnDifferentTokenHashAndFamilyId_forEachLogin() {
        LoginRequest req = new LoginRequest("test@test.com", "password123");
        User user = User.builder()
                .id(1L)
                .email(req.email())
                .passwordHash("hashed_pw")
                .build();

        when(mockUserService.login(req)).thenReturn(user);
        when(mockAccessTokenIssuer.issue(user)).thenReturn("access_token");

        authService.login(req); // device 1
        authService.login(req); // device 2

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(mockRefreshTokenRepository, times(2)).save(captor.capture());
        List<RefreshToken> saved = captor.getAllValues();

        assertThat(saved.get(0).getTokenHash()).isNotEqualTo(saved.get(1).getTokenHash());
        assertThat(saved.get(0).getFamilyId()).isNotEqualTo(saved.get(1).getFamilyId());
    }

    @Test
    void login_shouldIssueNoTokens_whenCredentialsAreInvalid() {
        LoginRequest req = new LoginRequest("test@test.com", "password123");

        when(mockUserService.login(req)).thenThrow(new InvalidCredentialsException("Invalid credentials"));

        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessageContaining("Invalid credentials");

        verifyNoInteractions(mockAccessTokenIssuer, mockRefreshTokenRepository);
    }

    private static String sha256Hex(String raw) throws NoSuchAlgorithmException {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
