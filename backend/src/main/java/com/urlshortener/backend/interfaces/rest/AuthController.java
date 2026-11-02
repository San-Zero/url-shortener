package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.LoginResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.dto.RegisterResponse;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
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
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(UserService userService, JwtTokenProvider jwtTokenProvider) {
        this.userService = userService;
        this.jwtTokenProvider = jwtTokenProvider;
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
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        User user = userService.login(request);
        String token = jwtTokenProvider.generateToken(user.getEmail(), user.getId());

        // TODO: refresh token先保留，這是進階主題
        return new LoginResponse(token, "");
    }
}
