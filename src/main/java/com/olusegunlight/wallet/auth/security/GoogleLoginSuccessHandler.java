package com.olusegunlight.wallet.auth.security;

import com.olusegunlight.wallet.auth.config.GoogleSignInProperties;
import com.olusegunlight.wallet.auth.service.GoogleLoginCodes;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.service.GoogleSignInException;
import com.olusegunlight.wallet.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(GoogleLoginSuccessHandler.class);

    private final UserService userService;
    private final GoogleLoginCodes loginCodes;
    private final GoogleSignInProperties properties;

    public GoogleLoginSuccessHandler(UserService userService, GoogleLoginCodes loginCodes,
                                     GoogleSignInProperties properties) {
        this.userService = userService;
        this.loginCodes = loginCodes;
        this.properties = properties;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OidcUser google = (OidcUser) authentication.getPrincipal();
        String target;
        try {
            if (!Boolean.TRUE.equals(google.getEmailVerified())) {
                throw new GoogleSignInException("email_not_verified");
            }
            String fullName = google.getFullName() != null ? google.getFullName() : google.getEmail();
            UserAccount user = userService.signInWithGoogle(google.getSubject(), google.getEmail(), fullName);
            target = UriComponentsBuilder.fromUri(properties.successRedirect())
                    .queryParam("code", loginCodes.issue(user.getEmail()))
                    .toUriString();
        } catch (GoogleSignInException ex) {
            log.warn("Refused Google sign-in for subject {}: {}", google.getSubject(), ex.getReason());
            target = UriComponentsBuilder.fromUri(properties.failureRedirect())
                    .queryParam("error", ex.getReason())
                    .toUriString();
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.sendRedirect(target);
    }
}
