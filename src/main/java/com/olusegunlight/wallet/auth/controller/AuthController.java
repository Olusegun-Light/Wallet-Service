package com.olusegunlight.wallet.auth.controller;

import com.olusegunlight.wallet.auth.dto.LoginRequest;
import com.olusegunlight.wallet.auth.dto.TokenResponse;
import com.olusegunlight.wallet.auth.service.TokenService;
import com.olusegunlight.wallet.auth.service.TokenService.AccessToken;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;

    public AuthController(AuthenticationManager authenticationManager, TokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        AccessToken token = tokenService.issue(authentication);

        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds());
    }
}
