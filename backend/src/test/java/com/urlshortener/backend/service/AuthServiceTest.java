package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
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
import java.time.ZonedDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
        assertThat(tokenPair.refreshTokenExpiresIn()).isEqualTo(Duration.ofDays(7));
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

    @Test
    void refresh_shouldIssueNewPairInSameFamily_keepingOriginalExpiry() throws Exception {
        String oldRaw = "old-raw-token";
        String oldHash = sha256Hex(oldRaw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        UUID familyId = UUID.randomUUID();
        ZonedDateTime originalExpiry = ZonedDateTime.parse("2026-10-08T00:00:00Z");
        RefreshToken old = RefreshToken.builder()
                .id(10L)
                .tokenHash(oldHash)
                .userId(1L)
                .familyId(familyId)
                .expiresAt(originalExpiry)
                .createdAt(now.minusDays(3))
                .usedAt(now)
                .build();
        User user = User.builder().id(1L).email("test@test.com").build();

        when(mockRefreshTokenRepository.markUsed(oldHash, now)).thenReturn(1);
        when(mockRefreshTokenRepository.findByTokenHash(oldHash)).thenReturn(Optional.of(old));
        when(mockUserService.findById(1L)).thenReturn(Optional.of(user));
        when(mockAccessTokenIssuer.issue(user)).thenReturn("new-access");

        TokenPair pair = authService.refresh(oldRaw);

        assertThat(pair.accessToken()).isEqualTo("new-access");
        assertThat(pair.refreshToken()).isNotEqualTo(oldRaw).matches("^[A-Za-z0-9_-]{43}$");
        assertThat(pair.refreshTokenExpiresIn()).isEqualTo(Duration.ofDays(3).plusMinutes(30)); // original expiry - now

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(mockRefreshTokenRepository).save(captor.capture());

        RefreshToken saved = captor.getValue();

        assertThat(saved.getTokenHash()).isEqualTo(sha256Hex(pair.refreshToken()));
        assertThat(saved.getUserId()).isEqualTo(1L);
        assertThat(saved.getFamilyId()).isEqualTo(familyId);
        assertThat(saved.getExpiresAt()).isEqualTo(originalExpiry);
        assertThat(saved.getCreatedAt().toInstant()).isEqualTo(now.toInstant());
        assertThat(saved.getUsedAt()).isNull();
        assertThat(saved.getRevokedAt()).isNull();
    }

    @Test
    void refresh_shouldIssueNothing_whenTokenCannotBeUsed() throws Exception {
        String raw = "raw-token";
        ZonedDateTime now = ZonedDateTime.now(clock);

        when(mockRefreshTokenRepository.markUsed(sha256Hex(raw), now)).thenReturn(0);

        assertThatThrownBy(() -> authService.refresh(raw))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("Refresh token is invalid, expired, or revoked.");

        verify(mockRefreshTokenRepository, never()).save(any());
        verify(mockRefreshTokenRepository, never()).revokeFamily(any(), any());
        verifyNoInteractions(mockUserService, mockAccessTokenIssuer);
    }

    @Test
    void refresh_shouldIssueNothing_whenUserNoLongerExists() throws Exception {
        String raw = "raw-token";
        String hash = sha256Hex(raw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        UUID familyId = UUID.randomUUID();
        ZonedDateTime originalExpiry = ZonedDateTime.parse("2026-10-08T00:00:00Z");
        RefreshToken old = RefreshToken.builder()
                .id(10L)
                .tokenHash(hash)
                .userId(1L)
                .familyId(familyId)
                .expiresAt(originalExpiry)
                .createdAt(now.minusDays(3))
                .usedAt(now)
                .build();

        when(mockRefreshTokenRepository.markUsed(hash, now)).thenReturn(1);
        when(mockRefreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(old));
        when(mockUserService.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(raw))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("Refresh token is invalid, expired, or revoked.");

        verify(mockRefreshTokenRepository, never()).save(any());
        verifyNoInteractions(mockAccessTokenIssuer);
    }

    @Test
    void refresh_shouldIssueNothing_whenUserIsSuspended() throws Exception {
        String raw = "raw-token";
        String hash = sha256Hex(raw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        UUID familyId = UUID.randomUUID();
        ZonedDateTime originalExpiry = ZonedDateTime.parse("2026-10-08T00:00:00Z");
        RefreshToken old = RefreshToken.builder()
                .id(10L)
                .tokenHash(hash)
                .userId(1L)
                .familyId(familyId)
                .expiresAt(originalExpiry)
                .createdAt(now.minusDays(3))
                .usedAt(now)
                .build();
        User suspendedUser = User.builder()
                .id(1L)
                .email("test@test.com")
                .createdAt(now.minusDays(4))
                .suspendedAt(now)
                .build();

        when(mockRefreshTokenRepository.markUsed(hash, now)).thenReturn(1);
        when(mockRefreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(old));
        when(mockUserService.findById(1L)).thenReturn(Optional.of(suspendedUser));

        assertThatThrownBy(() -> authService.refresh(raw))
                .isInstanceOf(InvalidRefreshTokenException.class)
                .hasMessageContaining("Refresh token is invalid, expired, or revoked.");

        verify(mockRefreshTokenRepository, never()).save(any());
        verifyNoInteractions(mockAccessTokenIssuer);
    }

    @Test
    void refresh_shouldRevokeTheWholeFamily_whenUsedTokenIsPresentedAgain() throws Exception {
        String raw = "replayed-token";
        String hash = sha256Hex(raw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        UUID familyId = UUID.randomUUID();
        RefreshToken used = RefreshToken.builder()
                .id(10L)
                .tokenHash(hash)
                .userId(1L)
                .familyId(familyId)
                .expiresAt(now.plusDays(4))
                .createdAt(now.minusDays(3))
                .usedAt(now.minusHours(1))
                .build();

        when(mockRefreshTokenRepository.markUsed(hash, now)).thenReturn(0);
        when(mockRefreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(used));

        assertThatThrownBy(() -> authService.refresh(raw)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(mockRefreshTokenRepository).revokeFamily(familyId, now);
        verify(mockRefreshTokenRepository, never()).save(any());
        verifyNoInteractions(mockUserService, mockAccessTokenIssuer);
    }

    @Test
    void refresh_shouldNotRevokeFamily_whenTokenIsUnusableButNeverUsed() throws Exception {
        String raw = "expired-token";
        String hash = sha256Hex(raw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        RefreshToken expired = RefreshToken.builder()
                .id(10L)
                .tokenHash(hash)
                .userId(1L)
                .familyId(UUID.randomUUID())
                .expiresAt(now.minusDays(1))
                .createdAt(now.minusDays(8))
                .build(); // usedAt is null: never rotated, just expired

        when(mockRefreshTokenRepository.markUsed(hash, now)).thenReturn(0);
        when(mockRefreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(raw)).isInstanceOf(InvalidRefreshTokenException.class);

        verify(mockRefreshTokenRepository, never()).revokeFamily(any(), any());
    }

    @Test
    void logout_shouldRevokeTheFamilyOfThePresentedToken() throws Exception {
        String raw = "current-token";
        String hash = sha256Hex(raw);
        ZonedDateTime now = ZonedDateTime.now(clock);
        UUID familyId = UUID.randomUUID();
        RefreshToken current = RefreshToken.builder()
                .id(10L)
                .tokenHash(hash)
                .userId(1L)
                .familyId(familyId)
                .expiresAt(now.plusDays(4))
                .createdAt(now.minusDays(3))
                .build();

        when(mockRefreshTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(current));

        authService.logout(raw);

        verify(mockRefreshTokenRepository).revokeFamily(familyId, now);
        verifyNoInteractions(mockUserService, mockAccessTokenIssuer);
    }

    @Test
    void logout_shouldDoNothing_whenTokenIsUnknown() {
        authService.logout("unknown-token"); // no exception: an unknown token gets the same 204
        verify(mockRefreshTokenRepository, never()).revokeFamily(any(), any());
    }

    private static String sha256Hex(String raw) throws NoSuchAlgorithmException {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
