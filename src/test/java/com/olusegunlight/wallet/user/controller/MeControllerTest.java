package com.olusegunlight.wallet.user.controller;

import com.olusegunlight.wallet.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;


@WebMvcTest(MeController.class)
@Import(SecurityConfig.class)
class MeControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void withoutATokenIs401AndAsksForABearerToken() {
        MvcTestResult result = mvc.get().uri("/api/v1/me").exchange();

        assertThat(result).headers().containsHeader("WWW-Authenticate");
        assertThat(result)
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("UNAUTHENTICATED"))
                .hasPathSatisfying("$.instance", v -> v.assertThat().isEqualTo("/api/v1/me"));
    }

    @Test
    void aValidTokenShowsWhoYouAre() {
        assertThat(mvc.get().uri("/api/v1/me")
                .with(jwt().jwt(token -> token.subject("ada@example.com"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> v.assertThat().isEqualTo("ada@example.com"))
                .hasPathSatisfying("$.authorities[0]", v -> v.assertThat().isEqualTo("ROLE_CUSTOMER"));
    }
}
