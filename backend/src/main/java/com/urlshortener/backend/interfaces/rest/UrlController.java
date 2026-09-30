package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/urls")
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping
    public ResponseEntity<CreateUrlResponse> createShortUrl(
            @Valid @RequestBody CreateUrlRequest request, Principal principal) {

        String email = principal.getName();
        CreateUrlResponse response = urlService.generateShortUrl(request, email);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
