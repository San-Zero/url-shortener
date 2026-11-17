package com.urlshortener.backend.integration;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

public class CreateUrlIntegrationTest extends IntegrationTestBase {

    @Autowired
    UrlService urlService;

    @Autowired
    UserService userService;

    @Test
    public void serviceRejectDuplicateCustomAlias() {
        CreateUrlRequest request = new CreateUrlRequest(
                "https://example.com", "prom", ZonedDateTime.now().plusDays(1));

        String email = "test@test.com";
        userService.register(new RegisterRequest(email, "password123"));

        urlService.generateShortUrl(request, email);

        assertThrows(DuplicateAliasException.class, () -> urlService.generateShortUrl(request, email));
    }
}
