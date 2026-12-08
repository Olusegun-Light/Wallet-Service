package com.olusegunlight.wallet.admin;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DevAdminSeederTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void theSeededAdminCanCallAdminEndpoints() {
        byte[] body = mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "ops@wallet.local", "password": "ops-password-dev"}
                        """)
                .exchange().getResponse().getContentAsByteArray();
        String token = JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.accessToken");

        assertThat(mvc.get().uri("/api/v1/admin/ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .hasStatusOk();
    }
}