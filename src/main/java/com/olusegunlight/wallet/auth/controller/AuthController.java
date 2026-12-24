package com.olusegunlight.wallet.auth.controller;

import com.olusegunlight.wallet.auth.dto.GoogleCodeRequest;
import com.olusegunlight.wallet.auth.dto.LoginRequest;
import com.olusegunlight.wallet.auth.dto.RefreshRequest;
import com.olusegunlight.wallet.auth.dto.TokenResponse;
import com.olusegunlight.wallet.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/google/exchange")
    public TokenResponse exchangeGoogleCode(@Valid @RequestBody GoogleCodeRequest request) {
        return authService.exchangeGoogleCode(request.code());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }
}
