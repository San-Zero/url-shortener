package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.config.AccountLimitProperties;
import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.AccountSuspendedException;
import com.urlshortener.backend.domain.exception.AuthenticatedUserNotFoundException;
import com.urlshortener.backend.domain.exception.AuthenticatedUserSuspendedException;
import com.urlshortener.backend.domain.exception.DuplicateEmailException;
import com.urlshortener.backend.domain.exception.InvalidCredentialsException;
import com.urlshortener.backend.domain.exception.RegistrationClosedException;
import com.urlshortener.backend.domain.exception.RegistrationQuotaExhaustedException;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    UserService userService;

    Clock clock;

    ZonedDateTime now;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-26T00:00:00Z"), ZoneOffset.UTC);
        now = ZonedDateTime.now(clock);
        userService = new UserService(userRepository, passwordEncoder, true, clock, new AccountLimitProperties(10, 3));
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

    /**
     * 並發註冊的輸家（P3.5-04）：pre-check 通過、INSERT 撞 UNIQUE → 409 不是 500。
     * 例外是 mock 丟的，只證明翻譯邏輯；flush 時機（adapter 的 saveAndFlush）這裡測不到。
     */
    @Test
    void register_uniqueViolationOnSave_throwsDuplicateEmail() {
        RegisterRequest req = new RegisterRequest("test@test.com", "password123");
        DataIntegrityViolationException dbError = new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"users_email_key\"");

        // pre-check 通過
        when(userRepository.existsByEmail("test@test.com")).thenReturn(false);
        // DB 說已經有了
        when(userRepository.save(any())).thenThrow(dbError);

        DuplicateEmailException thrown = assertThrows(DuplicateEmailException.class, () -> userService.register(req));
        assertThat(thrown.getCause()).isSameAs(dbError);
    }

    @Test
    void register_normalizesEmailToLowerCase() {
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        User user = userService.register(new RegisterRequest("Alice@Example.com", "password123"));

        verify(userRepository).existsByEmail("alice@example.com"); // 查重用小寫
        assertThat(user.getEmail()).isEqualTo("alice@example.com"); // 存進去的也是小寫
    }

    @Test
    void register_closed_throws_andNeverTouchesRepository() {
        UserService closed =
                new UserService(userRepository, passwordEncoder, false, clock, new AccountLimitProperties(10, 3));

        assertThrows(
                RegistrationClosedException.class,
                () -> closed.register(new RegisterRequest("test@test.com", "password123")));
        verifyNoInteractions(userRepository); // 釘住 #1：連 existsByEmail 都沒有呼叫
    }

    @Test
    void register_quotaExhausted_throws_andNeverChecksEmail() {
        when(userRepository.countByCreatedAfter(now.minusHours(24))).thenReturn(3L);

        assertThrows(
                RegistrationQuotaExhaustedException.class,
                () -> userService.register(new RegisterRequest("test@test.com", "password123")));
        verify(userRepository, never()).existsByEmail(any());
    }

    @Test
    void register_lastSlotQuota_success() {
        when(userRepository.countByCreatedAfter(now.minusHours(24))).thenReturn(2L);
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        User user = userService.register(new RegisterRequest("test@test.com", "password123"));

        assertThat(user.getCreatedAt().toInstant()).isEqualTo(now.toInstant());
    }

    @Test
    void login_matchesEmailCaseInsensitively() {
        User stored = User.builder()
                .id(1L)
                .email("alice@example.com")
                .passwordHash("hashed_pw")
                .build();
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(stored));
        when(passwordEncoder.matches("password123", "hashed_pw")).thenReturn(true);

        User user = userService.login(new LoginRequest("ALICE@Example.com", "password123"));

        assertThat(user.getId()).isEqualTo(1L);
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

    /**
     * 時序防護（P3.5-03）：email 不存在時也要跑一次 matches，而且用的是 encoder 產生的 dummy hash。
     * 時間差本身不測（flaky），改測「該跑的 BCrypt 有跑、參數對」。
     *
     * <p>⚠️ 不能用欄位上的 userService：它在 setUp 就呼叫了 constructor，那時 encode 還沒 stub
     * → dummyPasswordHash 是 null。mock 對 null 照樣回 false、測試照綠；但真的 BCryptPasswordEncoder 遇到 null
     * 會直接 return false、不跑 BCrypt → 防護失效卻沒有紅燈。所以先 stub encode，再自己 new。
     */
    @Test
    void login_unknownEmail_throws_andStillRunsBcrypt() {
        when(passwordEncoder.encode(anyString())).thenReturn("dummy_hash");
        UserService service =
                new UserService(userRepository, passwordEncoder, true, clock, new AccountLimitProperties(10, 3));
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());
        // 刻意 stub 成 true（mock 預設是 false）：模擬有人拿 dummy 的明文來登入。
        // 刪掉 UserService 的 optionalUser.isEmpty() 防護 → 這裡變成 NoSuchElementException → assertThrows 紅。
        // 用預設的 false 的話，防護被刪也照樣綠。
        when(passwordEncoder.matches("pw", "dummy_hash")).thenReturn(true);

        assertThrows(InvalidCredentialsException.class, () -> service.login(new LoginRequest("nobody@test.com", "pw")));
        // 確認有跑 BCrypt，而且 hash 是 encode 的產物：
        //   改回 orElseThrow → matches 沒被呼叫 → 紅；改成寫死的假字串 → 參數對不上 → 紅。
        verify(passwordEncoder).matches("pw", "dummy_hash");
    }

    @Test
    void login_suspended_correctPassword_throws() {
        User suspendedUser = User.builder()
                .id(1L)
                .email("test@test.com")
                .passwordHash("hashed_pw")
                .createdAt(ZonedDateTime.now().minusDays(1))
                .suspendedAt(ZonedDateTime.now())
                .build();

        LoginRequest req = new LoginRequest("test@test.com", "password");

        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(suspendedUser));
        when(passwordEncoder.matches("password", "hashed_pw")).thenReturn(true);

        assertThrows(AccountSuspendedException.class, () -> userService.login(req));
    }

    @Test
    void login_suspended_wrongPassword_throwsInvalidCredentials() {
        User suspendedUser = User.builder()
                .id(1L)
                .email("test@test.com")
                .passwordHash("hashed_pw")
                .createdAt(ZonedDateTime.now().minusDays(1))
                .suspendedAt(ZonedDateTime.now())
                .build();

        LoginRequest req = new LoginRequest("test@test.com", "wrong_password");

        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(suspendedUser));
        when(passwordEncoder.matches("wrong_password", "hashed_pw")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> userService.login(req));
    }

    @Test
    void getAuthenticatedUser_success() {
        User stored = User.builder().id(1L).email("test@test.com").build();
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(stored));

        User authenticatedUser = userService.getAuthenticatedUser("test@test.com");

        assertThat(authenticatedUser.getId()).isEqualTo(stored.getId());
        assertThat(authenticatedUser.getEmail()).isEqualTo(stored.getEmail());
    }

    @Test
    void getAuthenticatedUser_unknownEmail_throws() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(
                AuthenticatedUserNotFoundException.class, () -> userService.getAuthenticatedUser("nobody@test.com"));
    }

    @Test
    void getAuthenticatedUser_suspended_throws() {
        User suspendedUser = User.builder()
                .id(1L)
                .email("suspended-user@test.com")
                .suspendedAt(ZonedDateTime.now())
                .build();
        when(userRepository.findByEmail("suspended-user@test.com")).thenReturn(Optional.of(suspendedUser));

        assertThrows(
                AuthenticatedUserSuspendedException.class,
                () -> userService.getAuthenticatedUser("suspended-user@test.com"));
    }
}
