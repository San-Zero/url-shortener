package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.service.ClickService;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.RedirectTarget;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.ZonedDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/")
public class RedirectController {

    private final UrlService urlService;
    private final ClickService clickService;

    public RedirectController(UrlService urlService, ClickService clickService) {
        this.urlService = urlService;
        this.clickService = clickService;
    }

    @ApiResponse(
            responseCode = "302",
            description = "轉址到原始網址",
            headers =
                    @Header(name = "Location", description = "原始網址", schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(
            responseCode = "410",
            description = "短網址已過期或已停用",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "404",
            description = "短網址不存在",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Operation(
            summary = "短網址轉址",
            description = "瀏覽器會自動跟隨 302，Swagger UI 的 Try it out 因此顯示 Failed to fetch；請用 `curl -i` 驗證。")
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @GetMapping("/{shortCode:" + "${app.short-code.pattern}" + "}")
    public ResponseEntity<Void> redirectToOriginal(@PathVariable String shortCode, HttpServletRequest request) {
        ZonedDateTime clickedAt = ZonedDateTime.now();

        RedirectTarget redirectTarget = urlService
                .resolveForRedirect(shortCode)
                .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + shortCode));

        clickService.record(redirectTarget.id(), clickedAt, request.getRemoteAddr(), request.getHeader("User-Agent"));

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(redirectTarget.originalUrl()))
                .build();
    }
}
