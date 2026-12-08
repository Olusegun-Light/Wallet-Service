package com.olusegunlight.wallet.config;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void theDocsDeclareABearerTokenScheme() {
        assertThat(mvc.get().uri("/v3/api-docs"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.components.securitySchemes.bearerAuth.scheme",
                        v -> v.assertThat().isEqualTo("bearer"))
                .hasPathSatisfying("$.components.securitySchemes.bearerAuth.bearerFormat",
                        v -> v.assertThat().isEqualTo("JWT"));
    }
}