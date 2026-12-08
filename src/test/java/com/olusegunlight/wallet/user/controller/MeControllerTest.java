package com.olusegunlight.wallet.user.controller;

import com.olusegunlight.wallet.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@WebMvcTest(MeController.class)
@Import(SecurityConfig.class)
class MeControllerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void withoutCredentialsIs401() {
        assertThat(mvc.get().uri("/api/v1/me"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .headers().containsHeader("WWW-Authenticate");
    }

    @Test
    void anUnknownUserIs401() {
        assertThat(mvc.get().uri("/api/v1/me").with(httpBasic("nobody@example.com", "wrong")))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aSignedInUserSeesWhoTheyAre() {
        assertThat(mvc.get().uri("/api/v1/me").with(user("ada@example.com").roles("CUSTOMER")))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> v.assertThat().isEqualTo("ada@example.com"))
                .hasPathSatisfying("$.authorities[0]", v -> v.assertThat().isEqualTo("ROLE_CUSTOMER"));
    }
}
