package com.olusegunlight.wallet.auth.service;

import com.olusegunlight.wallet.auth.dto.TokenResponse;
import com.olusegunlight.wallet.auth.service.RefreshTokenService.Rotation;
import com.olusegunlight.wallet.auth.service.TokenService.AccessToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;
    private final LoginThrottle loginThrottle;
    private final GoogleLoginCodes googleLoginCodes;

    public AuthService(AuthenticationManager authenticationManager, UserDetailsService userDetailsService,
                       TokenService tokenService, RefreshTokenService refreshTokenService, LoginThrottle loginThrottle,
                       GoogleLoginCodes googleLoginCodes) {
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.loginThrottle = loginThrottle;
        this.googleLoginCodes = googleLoginCodes;
    }

    public TokenResponse login(String email, String password) {
        loginThrottle.checkAllowed(email);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
        } catch (AuthenticationException ex) {
            loginThrottle.recordFailure(email);
            throw ex;
        }
        loginThrottle.reset(email);
        return tokensFor(authentication, refreshTokenService.issue(authentication.getName()));
    }

    public TokenResponse exchangeGoogleCode(String code) {
        String email = googleLoginCodes.redeem(code);
        UserDetails user = userDetailsService.loadUserByUsername(email);
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
        return tokensFor(authentication, refreshTokenService.issue(email));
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
