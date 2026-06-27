package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.LoginRequest;
import com.urlshortener.backend.application.dto.LoginResponse;
import com.urlshortener.backend.application.dto.RegisterRequest;
import com.urlshortener.backend.application.dto.RegisterResponse;
import com.urlshortener.backend.application.service.UserService;
import com.urlshortener.backend.domain.model.User;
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

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new RegisterResponse(user.getId(), user.getEmail()));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.login(request);

        // TODO: 尚未實現JWT功能，先回傳空字串
        return ResponseEntity.status(HttpStatus.OK)
                .body(new LoginResponse("", ""));
    }
}