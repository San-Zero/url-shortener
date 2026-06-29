package com.urlshortener.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.port.UserRepository;
import com.urlshortener.backend.infrastructure.cache.RedisCacheService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class UrlServiceTest {

    @Test
    void generateShortUrl_shouldReturnShortCode() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UserRepository mockUserRepository = mock(UserRepository.class);
        RedisCacheService mockRedisCacheService = mock(RedisCacheService.class);
        UrlService service = new UrlService(mockRepo, mockUserRepository, mockRedisCacheService);

        CreateUrlRequest request = new CreateUrlRequest("https://example.com", null, null);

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

        User fakeUser = User.builder().id(99L).email("test@test.com").build();

        when(mockUserRepository.findByEmail("test@test.com")).thenReturn(Optional.of(fakeUser));
        when(mockRepo.save(any(Url.class)))
                .thenReturn(savedWithId)
                .thenReturn(savedWithCode);

        CreateUrlResponse response = service.generateShortUrl(request, "test@test.com");

        assertThat(response.getShortCode()).isEqualTo("b");
        assertThat(response.getOriginalUrl()).isEqualTo("https://example.com");

        ArgumentCaptor<Url> captor = ArgumentCaptor.forClass(Url.class);
        verify(mockRepo, times(2)).save(captor.capture());

        Url firstSave = captor.getAllValues().getFirst();
        assertThat(firstSave.getUserId()).isEqualTo(99L);
        assertThat(firstSave.getOriginalUrl()).isEqualTo("https://example.com");
    }

    @Test
    void findByShortCode_shouldReturnUrl_whenExists() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UserRepository mockUserRepository = mock(UserRepository.class);
        RedisCacheService mockRedisCacheService = mock(RedisCacheService.class);
        UrlService service = new UrlService(mockRepo, mockUserRepository, mockRedisCacheService);

        Url url = Url.builder().id(1L).originalUrl("https://example.com").customAlias("b").build();
        when(mockRepo.findByShortCode("b")).thenReturn(Optional.of(url));

        Optional<Url> result = service.findByShortCode("b");

        assertThat(result).isPresent();
        assertThat(result.get().getOriginalUrl()).isEqualTo("https://example.com");
    }

    @Test
    void findByShortCode_shouldReturnEmpty_whenNotFound() {
        UrlRepository mockRepo = mock(UrlRepository.class);
        UserRepository mockUserRepository = mock(UserRepository.class);
        RedisCacheService mockRedisCacheService = mock(RedisCacheService.class);
        UrlService service = new UrlService(mockRepo, mockUserRepository, mockRedisCacheService);

        when(mockRepo.findByShortCode("xx")).thenReturn(Optional.empty());

        Optional<Url> result = service.findByShortCode("xx");

        assertThat(result).isEmpty();
    }
}