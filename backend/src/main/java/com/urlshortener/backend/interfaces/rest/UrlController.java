package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/urls")
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(
            responseCode = "400",
            description = "請求無效，以 error 欄位區分：VALIDATION_ERROR（欄位驗證失敗，見 fields）、"
                    + "INVALID_ALIAS（別名是保留字）、MALFORMED_JSON（JSON 格式錯誤）",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "自訂別名已存在",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping
    public CreateUrlResponse createShortUrl(@Valid @RequestBody CreateUrlRequest request, Principal principal) {
        String email = principal.getName();

        return urlService.generateShortUrl(request, email);
    }
}
