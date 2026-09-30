package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import com.urlshortener.backend.domain.util.Base62Encoder;
import com.urlshortener.backend.infrastructure.cache.RedisCacheService;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UrlService {

    private final UrlRepository urlRepository;
    private final UserRepository userRepository;
    private final RedisCacheService cacheService;
    private static final Set<String> RESERVED = Set.of(
            "error",
            "actuator",
            "swagger-ui",
            "v3",
            "api",
            "admin",
            "login",
            "logout",
            "register",
            "health",
            "metrics",
            "static",
            "assets",
            "docs");

    public UrlService(UrlRepository urlRepository, UserRepository userRepository, RedisCacheService cacheService) {
        this.urlRepository = urlRepository;
        this.userRepository = userRepository;
        this.cacheService = cacheService;
    }

    @Transactional
    public CreateUrlResponse generateShortUrl(CreateUrlRequest request, String email) {
        Long userId = userRepository.findByEmail(email).map(User::getId).orElse(null);

        String alias =
                (request.getCustomAlias() == null || request.getCustomAlias().isBlank())
                        ? null
                        : request.getCustomAlias();

        if (alias != null && RESERVED.contains(alias)) {
            throw new InvalidAliasException("Alias " + alias + " is reserved and cannot be used");
        }

        if (alias != null && (urlRepository.existsByCustomAlias(alias) || urlRepository.existsByShortCode(alias))) {
            throw new DuplicateAliasException("Alias " + alias + " is already taken");
        }

        long id = urlRepository.nextId();
        String shortCode = Base62Encoder.encode(id);

        while (RESERVED.contains(shortCode)) {
            id = urlRepository.nextId();
            shortCode = Base62Encoder.encode(id);
        }

        Url url = Url.builder()
                .id(id)
                .originalUrl(request.getOriginalUrl())
                .customAlias(alias)
                .userId(userId)
                .createdAt(ZonedDateTime.now())
                .expiresAt(request.getExpiresAt())
                .shortCode(shortCode)
                .build();

        Url result;
        try {
            result = urlRepository.save(url);
        } catch (DataIntegrityViolationException e) {
            if (alias != null) {
                throw new DuplicateAliasException("Alias " + alias + " is already taken");
            }
            throw e;
        }

        return CreateUrlResponse.builder()
                .shortCode(result.getShortCode())
                .originalUrl(result.getOriginalUrl())
                .customAlias(result.getCustomAlias())
                .expiresAt(result.getExpiresAt())
                .build();
    }

    public Optional<Url> findByShortCode(String shortCode) {
        return cacheService
                .get(shortCode)
                .map(originalUrl -> Url.builder()
                        .shortCode(shortCode)
                        .originalUrl(originalUrl)
                        .build())
                .or(() -> findAndCache(shortCode));
    }

    private Optional<Url> findAndCache(String shortCode) {
        Optional<Url> storedUrlOptional =
                urlRepository.findByShortCode(shortCode).or(() -> urlRepository.findByCustomAlias(shortCode));

        storedUrlOptional.ifPresent(url -> {
            if (url.isExpired()) {
                throw new UrlExpiredException("This url has expired.");
            }
            cacheService.set(shortCode, url.getOriginalUrl(), url.getExpiresAt());
        });

        return storedUrlOptional;
    }
}
