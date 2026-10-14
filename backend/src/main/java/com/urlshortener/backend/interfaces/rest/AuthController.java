package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.LoginResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.dto.RegisterResponse;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
import com.urlshortener.backend.infrastructure.security.JwtTokenProvider;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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

    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegisterResponse(user.getId(), user.getEmail()));
    }

    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.login(request);

        String token = jwtTokenProvider.generateToken(user.getEmail(), user.getId());

        // TODO: refresh token先保留，這是進階主題
        return ResponseEntity.status(HttpStatus.OK).body(new LoginResponse(token, ""));
    }
}
