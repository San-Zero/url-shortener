package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.LogoutRequest;
import com.urlshortener.backend.application.dto.RefreshRequest;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.dto.RegisterResponse;
import com.urlshortener.backend.application.dto.TokenPair;
import com.urlshortener.backend.application.dto.TokenResponse;
import com.urlshortener.backend.application.service.AuthService;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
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
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/register")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);

        return new RegisterResponse(user.getId(), user.getEmail());
    }

    @ResponseStatus(HttpStatus.OK) // 執行期本來就是 200；有 @ApiResponse 時不寫，springdoc 會把 200 從文件拿掉
    @ApiResponse(
            responseCode = "400",
            description = "無效的請求，缺少必要欄位或格式錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "401",
            description = "帳號或密碼錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        TokenPair tokens = authService.login(request);

        return new TokenResponse(tokens.accessToken(), tokens.refreshToken());
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(
            responseCode = "400",
            description = "無效的請求，缺少必要欄位或格式錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @SecurityRequirements // 公開：持有 refresh token 本身就是憑證；不存在或已失效的 token 也回 204
    @PostMapping("/logout")
    public void logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.refreshToken());
    }

    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(
            responseCode = "400",
            description = "無效的請求，缺少必要欄位或格式錯誤",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "401",
            description = "refresh token 無效、過期或已作廢",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @SecurityRequirements // 公開：來換新的人，access token 通常已經過期
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        TokenPair tokens = authService.refresh(request.refreshToken());

        return new TokenResponse(tokens.accessToken(), tokens.refreshToken());
    }
}
