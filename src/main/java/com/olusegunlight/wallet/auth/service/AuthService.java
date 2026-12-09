package com.olusegunlight.wallet.auth.service;

import com.olusegunlight.wallet.auth.dto.TokenResponse;
import com.olusegunlight.wallet.auth.service.RefreshTokenService.Rotation;
import com.olusegunlight.wallet.auth.service.TokenService.AccessToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(AuthenticationManager authenticationManager, UserDetailsService userDetailsService,
                       TokenService tokenService, RefreshTokenService refreshTokenService) {
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
    }

    public TokenResponse login(String email, String password) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password));
        return tokensFor(authentication, refreshTokenService.issue(authentication.getName()));
    }

    public TokenResponse refresh(String refreshToken) {
        Rotation rotation = refreshTokenService.rotate(refreshToken);
        UserDetails user = userDetailsService.loadUserByUsername(rotation.email());
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
        return tokensFor(authentication, rotation.refreshToken());
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private TokenResponse tokensFor(Authentication authentication, String refreshToken) {
        AccessToken accessToken = tokenService.issue(authentication);
        return new TokenResponse(accessToken.value(), "Bearer", accessToken.expiresInSeconds(), refreshToken);
    }
}
