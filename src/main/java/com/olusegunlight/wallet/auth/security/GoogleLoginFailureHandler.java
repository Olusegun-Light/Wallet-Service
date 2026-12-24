package com.olusegunlight.wallet.auth.security;

import com.olusegunlight.wallet.auth.config.GoogleSignInProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
public class GoogleLoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleLoginFailureHandler.class);

    private final GoogleSignInProperties properties;

    public GoogleLoginFailureHandler(GoogleSignInProperties properties) {
        this.properties = properties;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        log.warn("Google sign-in failed: {}", exception.getMessage());
        response.sendRedirect(UriComponentsBuilder.fromUri(properties.failureRedirect())
                .queryParam("error", "google_sign_in_failed")
                .toUriString());
    }
}
