package com.olusegunlight.wallet.admin.controller;

import com.olusegunlight.wallet.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(AdminController.class)
@Import(SecurityConfig.class)
class AdminControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void anonymousIs401() {
        assertThat(mvc.get().uri("/api/v1/admin/ping")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aCustomerIs403() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(user("ada@example.com").roles("CUSTOMER")))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void anAdminIs200() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(user("ops@example.com").roles("ADMIN")))
                .hasStatusOk();
    }
}
