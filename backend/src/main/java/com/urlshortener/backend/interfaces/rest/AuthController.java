package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.dto.RegisterResponse;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.application.dto.TokenResponse;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.RefreshTokenCookie;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String REFRESH_TOKEN_COOKIE = RefreshTokenCookie.NAME;
    private static final String CSRF_HEADER = "X-CSRF-Protection";

    private final UserService userService;
    private final AuthService authService;

    public AuthController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(
            responseCode = "400",
            description = "無效的請求，缺少必要欄位或格式錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "409",
            description = "帳號已存在",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "429",
            description = "註冊太頻繁：同一個來源超過限流（about:blank，帶 Retry-After 秒數）；"
                    + "全站 24 小時內的新帳號額度用完（/problems/registration-quota-exhausted，沒有 Retry-After）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/register")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);

        return new RegisterResponse(user.getId(), user.getEmail());
    }

    @ApiResponse(
            responseCode = "200",
            headers =
                    @Header(
                            name = HttpHeaders.SET_COOKIE,
                            schema = @Schema(type = "string"),
                            description =
                                    "refresh token 放在 `__Host-refresh_token` cookie（HttpOnly、Secure、SameSite=Strict、Path=/），JavaScript 讀不到；只有 refresh 和 logout 會讀它。Max-Age 是這次登入剩下的時間，換新不會延長。"))
    @ApiResponse(
            responseCode = "400",
            description = "無效的請求，缺少必要欄位或格式錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "401",
            description = "帳號密碼錯誤或缺少 `X-CSRF-Protection` header",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "403",
            description = "密碼正確，但帳號已被停權",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Parameter(
            name = CSRF_HEADER,
            in = ParameterIn.HEADER,
            schema = @Schema(type = "string", example = "1"),
            required = true,
            description = "不限制值，只檢查這個 header 是否存在")
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        TokenPair tokens = authService.login(request);
        ResponseCookie cookie = refreshTokenCookie(tokens.refreshToken(), tokens.refreshTokenExpiresIn());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new TokenResponse(tokens.accessToken()));
    }

    @ApiResponse(
            responseCode = "204",
            headers =
                    @Header(
                            name = HttpHeaders.SET_COOKIE,
                            schema = @Schema(type = "string"),
                            description =
                                    "清除 `__Host-refresh_token` cookie（值為空、Max-Age=0）；沒帶 cookie 或 token 已失效時也照樣送出。"))
    @ApiResponse(
            responseCode = "401",
            description = "缺少 `X-CSRF-Protection` header",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Parameter(
            name = CSRF_HEADER,
            in = ParameterIn.HEADER,
            schema = @Schema(type = "string", example = "1"),
            required = true,
            description = "不限制值，只檢查這個 header 是否存在")
    @SecurityRequirements // 公開：持有 refresh token 本身就是憑證；不存在或已失效的 token 也回 204
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            authService.logout(refreshToken);
        }
        ResponseCookie cookie = refreshTokenCookie("", Duration.ZERO);

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    @ApiResponse(
            responseCode = "200",
            headers =
                    @Header(
                            name = HttpHeaders.SET_COOKIE,
                            schema = @Schema(type = "string"),
                            description =
                                    "refresh token 放在 `__Host-refresh_token` cookie（HttpOnly、Secure、SameSite=Strict、Path=/），JavaScript 讀不到；只有 refresh 和 logout 會讀它。Max-Age 是這次登入剩下的時間，換新不會延長。"))
    @ApiResponse(
            responseCode = "401",
            description = "沒帶 refresh token cookie，token 無效、過期、已作廢，帳號已被停權，或缺少 `X-CSRF-Protection` header",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Parameter(
            name = CSRF_HEADER,
            in = ParameterIn.HEADER,
            schema = @Schema(type = "string", example = "1"),
            required = true,
            description = "不限制值，只檢查這個 header 是否存在")
    @SecurityRequirements // 公開：來換新的人，access token 通常已經過期
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        TokenPair tokens = authService.refresh(refreshToken);
        ResponseCookie cookie = refreshTokenCookie(tokens.refreshToken(), tokens.refreshTokenExpiresIn());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(new TokenResponse(tokens.accessToken()));
    }

    // __Host- 前綴：瀏覽器只收 Secure、Path=/、沒有 Domain 的 cookie；改了其中一項，cookie 會被直接丟掉，不會報錯
    private ResponseCookie refreshTokenCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
