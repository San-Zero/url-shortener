package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.Url;
import com.urlshortener.backend.domain.port.UrlRepository;
import com.urlshortener.backend.domain.util.Base62Encoder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public class GeneratedCodeAliasCollisionIntegrationTest extends IntegrationTestBase {

    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    @Autowired
    UrlRepository urlRepository;

    @Test
    void generatedShortCode_shouldNotTakeOverExistingAlias() {
        long n = urlRepository.nextId();
        String alias = Base62Encoder.encode(n + 2);
        String emailA = "a@test.com";
        String emailB = "b@test.com";

        userService.register(new RegisterRequest(emailA, "password123"));
        userService.register(new RegisterRequest(emailB, "password123"));

        urlService.generateShortUrl(new CreateUrlRequest("https://a.example.com", alias, null), emailA);
        CreateUrlResponse b =
                urlService.generateShortUrl(new CreateUrlRequest("https://b.example.com", null, null), emailB);

        assertThat(b.getShortCode()).isNotEqualTo(alias);
        assertThat(urlService.findByCodeIncludingExpired(alias))
                .map(Url::getOriginalUrl)
                .contains("https://a.example.com");
    }
}
