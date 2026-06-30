package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import com.urlshortener.backend.domain.util.Base62Encoder;
import com.urlshortener.backend.infrastructure.cache.RedisCacheService;
import java.time.ZonedDateTime;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UrlService {

    private final UrlRepository urlRepository;
    private final UserRepository userRepository;
    private final RedisCacheService cacheService;

    public UrlService(UrlRepository urlRepository, UserRepository userRepository, RedisCacheService cacheService) {
        this.urlRepository = urlRepository;
        this.userRepository = userRepository;
        this.cacheService = cacheService;
    }


    @Transactional
    public CreateUrlResponse generateShortUrl(CreateUrlRequest request, String email) {
        Long userId = userRepository.findByEmail(email)
                .map(User::getId)
                .orElse(null);

        String alias = (request.getCustomAlias() == null || request.getCustomAlias().isBlank())
                ? null : request.getCustomAlias();

        if (alias != null && (urlRepository.existsByCustomAlias(alias) || urlRepository.existsByShortCode(alias))) {
            throw new DuplicateAliasException("Alias " + alias + " is already taken");
        }

        Url url = Url.builder()
                .originalUrl(request.getOriginalUrl())
                .customAlias(alias)
                .userId(userId)
                .createdAt(ZonedDateTime.now())
                .expiresAt(request.getExpiresAt())
                .build();

        Url result;
        try {
            Url savedUrl = urlRepository.save(url);
            String shortCode = Base62Encoder.encode(savedUrl.getId());
            Url finalUrl = Url.builder()
                    .id(savedUrl.getId())
                    .shortCode(shortCode)
                    .originalUrl(request.getOriginalUrl())
                    .customAlias(alias)
                    .userId(userId)
                    .createdAt(savedUrl.getCreatedAt())
                    .expiresAt(savedUrl.getExpiresAt())
                    .build();
            result = urlRepository.save(finalUrl);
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
        return cacheService.get(shortCode)
                .map(originalUrl -> Url.builder()
                        .shortCode(shortCode)
                        .originalUrl(originalUrl)
                        .build())
                .or(() -> findAndCache(shortCode));
    }

    private Optional<Url> findAndCache(String shortCode) {
        Optional<Url> storedUrlOptional = urlRepository.findByShortCode(shortCode)
                .or(() -> urlRepository.findByCustomAlias(shortCode));

        storedUrlOptional.ifPresent(url -> {
            if (url.isExpired()) {
                throw new UrlExpiredException("This url has expired.");
            }
            cacheService.set(shortCode, url.getOriginalUrl(), url.getExpiresAt());
        });

        return storedUrlOptional;
    }
}