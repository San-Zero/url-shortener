package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.config.RefreshTokenProperties;
import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.domain.model.RefreshToken;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.AccessTokenIssuer;
import com.urlshortener.backend.domain.port.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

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

        return new TokenPair(accessToken, raw);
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
