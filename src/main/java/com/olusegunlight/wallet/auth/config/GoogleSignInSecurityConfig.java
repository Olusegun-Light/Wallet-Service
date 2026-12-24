package com.olusegunlight.wallet.auth.config;

import com.olusegunlight.wallet.auth.security.GoogleLoginFailureHandler;
import com.olusegunlight.wallet.auth.security.GoogleLoginSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class GoogleSignInSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain googleSignInChain(HttpSecurity http, GoogleLoginSuccessHandler successHandler,
                                          GoogleLoginFailureHandler failureHandler) throws Exception {
        http
                .securityMatcher("/oauth2/**", "/login/oauth2/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(successHandler)
                        .failureHandler(failureHandler));
        return http.build();
    }
}
