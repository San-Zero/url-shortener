package com.urlshortener.backend.infrastructure.security;

import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.AccessTokenIssuer;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider implements AccessTokenIssuer {

    private static final String USER_ID_CLAIM = "userId";

    private final Duration expiration;

    private final SecretKey secretKey;

    // secret 刻意不搬進 JwtProperties：@Value 找不到 JWT_SECRET 會啟動失敗，
    // @ConfigurationProperties 卻會把 "${JWT_SECRET}" 字面值當成 secret 照常啟動（P3.5-02 的 fail fast 就沒了）
    public JwtTokenProvider(@Value("${jwt.secret}") String secret, JwtProperties jwtProperties) {
        this.expiration = jwtProperties.expiration();
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String issue(User user) {
        return generateToken(user.getEmail(), user.getId());
    }

    public String generateToken(String email, long userId) {
        return Jwts.builder()
                .subject(email)
                .claim(USER_ID_CLAIM, userId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration.toMillis()))
                .signWith(secretKey)
                .compact();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
        return true;
    }

    public String getEmailFromToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    public Long getUserIdFromToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get(USER_ID_CLAIM, Long.class);
    }
}
