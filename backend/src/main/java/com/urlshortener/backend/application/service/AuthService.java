package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.config.RefreshTokenProperties;
import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.domain.model.RefreshToken;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.AccessTokenIssuer;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    // thread-safe: one instance shared by every request
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenProperties refreshTokenProperties;
    private final Clock clock;

    public AuthService(
            UserService userService,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenProperties refreshTokenProperties,
            Clock clock) {
        this.userService = userService;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenProperties = refreshTokenProperties;
        this.clock = clock;
    }

    public TokenPair login(LoginRequest request) {
        User user = userService.login(request);

        ZonedDateTime now = ZonedDateTime.now(clock);

        return issueTokenPair(user, UUID.randomUUID(), now.plus(refreshTokenProperties.expiration()), now);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        ZonedDateTime now = ZonedDateTime.now(clock);

        refreshTokenRepository
                .findByTokenHash(sha256Hex(rawRefreshToken))
                .ifPresent(token -> revokeFamily(token.getFamilyId(), now));
    }

    // noRollbackFor：回 401 時，下面 revokeFamily 的作廢也要 commit；照預設，例外會讓它跟著 rollback。
    // 限制：這個例外只能直接從本方法丟出（從別的 @Transactional bean 丟出仍會 rollback，還會變成 500），
    // 也不能在 issueTokenPair 之後丟（新 token 會存進 DB，呼叫者卻拿到 401）。
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenPair refresh(String rawRefreshToken) {
        String tokenHash = sha256Hex(rawRefreshToken);
        ZonedDateTime now = ZonedDateTime.now(clock);

        if (refreshTokenRepository.markUsed(tokenHash, now) == 0) {
            // 已經換過的 token 又被拿來用：可能有人持有副本，整個 family 一起作廢（RFC 9700 §4.14.2）。
            // 過期、已作廢但沒換過、或不存在的 token，只回 401。
            refreshTokenRepository
                    .findByTokenHash(tokenHash)
                    .filter(token -> token.getUsedAt() != null)
                    .ifPresent(token -> {
                        revokeFamily(token.getFamilyId(), now);
                        log.atWarn()
                                .setMessage("Refresh token reuse detected, family revoked")
                                .addKeyValue("familyId", token.getFamilyId())
                                // 不能叫 userId：請求帶 access token 時，MDC 已有呼叫者的 userId，
                                // 同名 key 會讓 JSON writer 丟例外、整行 log 消失。兩者不同＝有人用自己的帳號重放別人的 token。
                                .addKeyValue("familyUserId", token.getUserId())
                                .log();
                    });

            throw new InvalidRefreshTokenException();
        }

        RefreshToken old = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalStateException("Refresh token row missing right after markUsed"));

        // 幾乎不會發生：refresh_tokens.user_id 設了 ON DELETE CASCADE，刪除帳號時券會一起被刪，上面的 markUsed 早就回 0。
        // 仍然回和其他換新失敗一樣的 401：對外只有一種錯誤類型，呼叫者分辨不出「這張券曾經是真的」。
        // 被停權也走這裡：前端只把這種 401 當成登出。
        User user = userService
                .findById(old.getUserId())
                .filter(Predicate.not(User::isSuspended))
                .orElseThrow(InvalidRefreshTokenException::new);

        return issueTokenPair(user, old.getFamilyId(), old.getExpiresAt(), now);
    }

    private TokenPair issueTokenPair(User user, UUID familyId, ZonedDateTime expiresAt, ZonedDateTime now) {
        String accessToken = accessTokenIssuer.issue(user);
        String raw = generateRawToken();

        RefreshToken refreshToken = RefreshToken.builder()
                .tokenHash(sha256Hex(raw))
                .userId(user.getId())
                .familyId(familyId)
                .expiresAt(expiresAt)
                .usedAt(null)
                .revokedAt(null)
                .createdAt(now)
                .build();

        refreshTokenRepository.save(refreshToken);

        return new TokenPair(accessToken, raw, Duration.between(now, expiresAt));
    }

    // revokeFamily 只改得到語句開始時已 commit 的列，看不到同時進行的 refresh 剛插入的新 token（READ COMMITTED）。
    // 先鎖這個 family 還有效的 token：進行中的 refresh 鎖著它，這裡會等到它 commit，之後的 UPDATE 才看得到新 token。
    // 鎖只用來排隊，不要拿查到幾列來決定要不要撤銷：等完之後常常是 0 列（舊 token 已被用掉，新 token 不在這次查詢裡）。
    private void revokeFamily(UUID familyId, ZonedDateTime now) {
        refreshTokenRepository.lockValidTokens(familyId);
        refreshTokenRepository.revokeFamily(familyId, now);
    }

    // 32 bytes = 256 bits; nobody can guess it, so a fast hash is enough
    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); // 43 chars, no '='
    }

    // DB stores only this; the raw token never goes below the service
    private static String sha256Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256"); // new per call: not thread-safe
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest); // 64 lowercase hex chars
        } catch (NoSuchAlgorithmException e) {
            // every Java platform must support SHA-256 (MessageDigest Javadoc)
            throw new IllegalStateException(e);
        }
    }
}
