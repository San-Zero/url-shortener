package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
            description = "請求無效，以 type 區分：/problems/validation-error（欄位驗證失敗，見 errors）、"
                    + "/problems/invalid-alias（別名是保留字）、/problems/unreadable-body（body 缺少或無法解析）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "409",
            description = "自訂別名已存在",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @PostMapping
    public CreateUrlResponse createShortUrl(@Valid @RequestBody CreateUrlRequest request, Principal principal) {
        String email = principal == null ? null : principal.getName();

        return urlService.generateShortUrl(request, email);
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(
            responseCode = "403",
            description = "不是這個短網址的擁有者",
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
    @Operation(summary = "停用短網址", description = "軟刪除：連結改回 410，code 不會再分配給別人；重複停用也回 204。")
    @DeleteMapping("/{code}")
    public void deactivate(@PathVariable String code, Principal principal) {
        urlService.deactivate(code, principal.getName());
    }
}
