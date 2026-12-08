package com.olusegunlight.wallet.admin;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class DevAdminSeederTest {
    @Autowired
    MockMvcTester mvc;

    @Test
    void theSeededAdminCanCallAdminEndpoints() {
        assertThat(mvc.get().uri("/api/v1/admin/ping").with(httpBasic("ops@wallet.local", "ops-password-dev")))
                .hasStatusOk();
    }
}
