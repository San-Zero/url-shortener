package com.urlshortener.backend.application.service;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.util.Base62Encoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Optional;

@Service
public class UrlService {

    private final UrlRepository urlRepository;

    public UrlService(UrlRepository urlRepository) {
        this.urlRepository = urlRepository;
    }


    @Transactional
    public CreateUrlResponse generateShortUrl(CreateUrlRequest request) {
        String alias = (request.getCustomAlias() == null || request.getCustomAlias().isBlank())
                ? null : request.getCustomAlias();

        Url url = Url.builder()
                .originalUrl(request.getOriginalUrl())
                .customAlias(alias)
                .createdAt(ZonedDateTime.now())
                .build();

        Url savedUrl = urlRepository.save(url);
        String shortCode = Base62Encoder.encode(savedUrl.getId());
        Url finalUrl = Url.builder()
                .id(savedUrl.getId())
                .shortCode(shortCode)
                .originalUrl(request.getOriginalUrl())
                .customAlias(alias)
                .createdAt(savedUrl.getCreatedAt())
                .build();
        Url result = urlRepository.save(finalUrl);

        return CreateUrlResponse.builder()
                .shortCode(result.getShortCode())
                .originalUrl(result.getOriginalUrl())
                .customAlias(result.getCustomAlias())
                .build();
    }

    public Optional<Url> findByShortCode(String shortCode) {
        return urlRepository.findByShortCode(shortCode);
    }
}