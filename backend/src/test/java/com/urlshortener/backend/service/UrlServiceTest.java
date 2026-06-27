package com.urlshortener.backend.service;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class UrlServiceTest {

    @Test
    void generateShortUrl_shouldReturnShortCode() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UrlService service = new UrlService(mockRepo);

        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null);

        Url savedWithId = Url.builder()
                .id(1L)
                .originalUrl(request.getOriginalUrl())
                .customAlias(request.getCustomAlias())
                .build();

        Url savedWithCode = Url.builder()
                .id(1L)
                .shortCode("b")
                .originalUrl(request.getOriginalUrl())
                .customAlias(request.getCustomAlias())
                .build();

        when(mockRepo.save(any(Url.class)))
                .thenReturn(savedWithId)
                .thenReturn(savedWithCode);

        CreateUrlResponse response = service.generateShortUrl(request);

        assertThat(response.getShortCode()).isEqualTo("b");
        assertThat(response.getOriginalUrl()).isEqualTo("https://example.com");

        verify(mockRepo, times(2)).save(any(Url.class));
    }

    @Test
    void findByShortCode_shouldReturnUrl_whenExists() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UrlService service = new UrlService(mockRepo);

        Url url = Url.builder().id(1L).originalUrl("https://example.com").customAlias("b").build();
        when(mockRepo.findByShortCode("b")).thenReturn(Optional.of(url));

        Optional<Url> result = service.findByShortCode("b");

        assertThat(result).isPresent();
        assertThat(result.get().getOriginalUrl()).isEqualTo("https://example.com");
    }

    @Test
    void findByShortCode_shouldReturnEmpty_whenNotFound() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UrlService service = new UrlService(mockRepo);

        when(mockRepo.findByShortCode("xx")).thenReturn(Optional.empty());

        Optional<Url> result = service.findByShortCode("xx");

        assertThat(result).isEmpty();
    }
}