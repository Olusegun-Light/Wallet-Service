package com.olusegunlight.wallet.admin.controller;

import com.olusegunlight.wallet.user.service.UserService;
import com.olusegunlight.wallet.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.http.MediaType;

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

    @MockitoBean
    UserService userService;

    @Test
    void anonymousIs401() {
        assertThat(mvc.get().uri("/api/v1/admin/ping"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("UNAUTHENTICATED"));
    }

    @Test
    void aCustomerIs403() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(user("ada@example.com").roles("CUSTOMER")))
                .hasStatus(HttpStatus.FORBIDDEN)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("ACCESS_DENIED"));
    }

    @Test
    void anAdminIs200() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(user("ops@example.com").roles("ADMIN")))
                .hasStatusOk();
    }

    @Test
    void anOpsUserCanReachTheAdminArea() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(user("sade@example.com").roles("OPS")))
                .hasStatusOk();
    }
}
