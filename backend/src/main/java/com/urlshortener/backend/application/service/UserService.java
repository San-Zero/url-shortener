package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.config.AccountLimitProperties;
import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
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
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class UserService {

    private static final Duration REGISTRATION_LIMIT_WINDOW = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyPasswordHash;
    private final boolean registrationEnabled;
    private final Clock clock;
    private final AccountLimitProperties accountLimitProperties;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.registration.enabled:false}") boolean registrationEnabled,
            Clock clock,
            AccountLimitProperties accountLimitProperties) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        // 時序防護用的假 hash（P3.5-03）：email 不存在時拿它跑一次 matches，見 login。
        // ⚠️ 必須由同一個 passwordEncoder 產生：cost 寫在 hash 裡，cost 不同、花的時間就不同；
        //    寫死的假字串（格式不像 BCrypt）或 null 會讓 BCryptPasswordEncoder.matches 直接 return false，
        //    不跑 BCrypt → 防護無聲失效。
        // 只在建構時算一次：若每次登入才 encode，查無此人會變成兩次 BCrypt，時間差反而倒過來。
        this.dummyPasswordHash = passwordEncoder.encode("dummy");
        this.registrationEnabled = registrationEnabled;
        this.clock = clock;
        this.accountLimitProperties = accountLimitProperties;
    }

    @Transactional
    public User register(RegisterRequest request) {
        // 必須是第一行（B-17）：挪到 existsByEmail 之後，關閉時已註冊的 email 會回 409、其他回 403 → 可列舉 email。
        // 放在 service、不放 controller：之後其他建立帳號的路徑（B-07 OAuth）也要經過同一個開關。
        if (!registrationEnabled) {
            throw new RegistrationClosedException("Registration is closed on this server.");
        }

        ZonedDateTime now = ZonedDateTime.now(clock);
        // 必須在 existsByEmail 之前：額度滿時已註冊的 email 會回 409、其他回 429 → 可列舉 email
        requireRegistrationQuota(now);

        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException("Email already in use: " + email);
        }

        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .createdAt(now)
                .build();

        // existsByEmail 擋不住並發（雙方都看不到對方未 commit 的 INSERT）；真正的防線是 users.email 的 UNIQUE（P3.5-04）。
        // 無條件翻成 409 的前提：INSERT 的現實失敗只剩 email 重複（過長已被 @Size 擋下）——users 加約束時要重新檢查。
        // ⚠️ 只能丟例外離開：交易已 aborted，catch 裡查 DB 會失敗；吞掉則 commit 時 UnexpectedRollbackException → 500。
        User savedUser;
        try {
            savedUser = userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateEmailException("Email already in use: " + email, e);
        }

        // 不能叫 userId：請求帶 access token 時會和 MDC 的 userId 撞名，整行 log 會消失
        log.atInfo()
                .setMessage("Account registered")
                .addKeyValue("newUserId", savedUser.getId())
                .log();

        return savedUser;
    }

    public User login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        Optional<User> optionalUser = userRepository.findByEmail(email);

        // 防 user enumeration（P3.5-03 決策 4）：email 不存在時也跑一次完整的 BCrypt。
        // 否則「查無此人」幾乎立刻回 401、「密碼錯」要等一次 BCrypt → 靠回應時間就能分辨 email 有沒有註冊。
        // ⚠️ 不要「簡化」回 orElseThrow：時間差本身測不出來，
        //    由 UserServiceTest.login_unknownEmail_throws_andStillRunsBcrypt 守住「有跑 matches」。
        // ⚠️ 前提是 /api/auth/login 有限流（RateLimitFilter）；少了限流，這條路徑就是不需要帳號的 CPU 放大器。
        // 兩條路徑共用同一個 matches 呼叫 → 日後不會只改到其中一條。
        String passwordHash = optionalUser.map(User::getPasswordHash).orElse(dummyPasswordHash);

        boolean passwordMatches = passwordEncoder.matches(request.password(), passwordHash);

        // ⚠️ isEmpty() 是承重的，不是多餘：dummy 的明文就在原始碼裡，
        //    拿不存在的 email + 該明文登入時 passwordMatches 會是 true。
        //    少了它 → optionalUser.get() 丟 NoSuchElementException → 500，
        //    而「500 vs 401」本身就洩漏 email 是否存在（一個 request 就分得出來）。
        if (optionalUser.isEmpty() || !passwordMatches) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        // 必須在密碼比對之後：提早檢查的話，隨便打密碼就能查出 email 有註冊、被停權
        User user = optionalUser.get();

        if (user.isSuspended()) {
            throw new AccountSuspendedException("This account has been suspended.");
        }

        return user;
    }

    /**
     * 用 token 裡的 email 找出目前登入的使用者。需要身分的操作都經過這裡，「查不到怎麼辦」只有這一個答案。
     *
     * @throws AuthenticatedUserNotFoundException token 還有效、帳號卻已經不在（例如被刪除）；會被轉成和 token 過期一樣的 401
     * @throws AuthenticatedUserSuspendedException token 還有效、帳號卻已經停權；會被轉成和 token 過期一樣的 401
     */
    public User getAuthenticatedUser(String email) {
        // 不做 normalize：email 來自 token，token 是用資料庫裡的 email（註冊時已轉小寫）簽發的
        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() -> new AuthenticatedUserNotFoundException("Authenticated user no longer exists."));

        if (user.isSuspended()) {
            throw new AuthenticatedUserSuspendedException("Authenticated user is suspended.");
        }

        return user;
    }

    // 回傳 Optional，讓呼叫者決定找不到資料後要怎麼處理
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public void lockById(Long id) {
        userRepository.lockById(id);
    }

    private static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private void requireRegistrationQuota(ZonedDateTime now) {
        long count = userRepository.countByCreatedAfter(now.minus(REGISTRATION_LIMIT_WINDOW));

        if (count >= accountLimitProperties.newAccountsPerDay()) {
            throw new RegistrationQuotaExhaustedException(
                    "New account registration has reached its limit for now. Please try again later.");
        }
    }
}
