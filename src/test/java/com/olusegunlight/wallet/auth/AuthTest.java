package com.olusegunlight.wallet.auth;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JwtEncoder jwtEncoder;

    @Test
    void loginReturnsABearerTokenThatSignsYouIn() {
        String email = registeredCustomer();

        assertThat(login(email, PASSWORD))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.tokenType", v -> v.assertThat().isEqualTo("Bearer"))
                .hasPathSatisfying("$.expiresIn", v -> v.assertThat().isEqualTo(900));

        assertThat(mvc.get().uri("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(email))))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> v.assertThat().isEqualTo(email))
                .hasPathSatisfying("$.authorities[0]", v -> v.assertThat().isEqualTo("ROLE_CUSTOMER"));
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() {
        String email = registeredCustomer();

        assertThat(login(email, "not-the-password"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_CREDENTIALS"));

        assertThat(login("nobody-" + UUID.randomUUID() + "@example.com", PASSWORD))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_CREDENTIALS"));
    }

    @Test
    void aTamperedTokenIs401() {
        String token = tokenFor(registeredCustomer());
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(mvc.get().uri("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer(tampered)))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void anExpiredTokenIs401() {
        Instant anHourAgo = Instant.now().minusSeconds(3600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("wallet-service")
                .subject("ada@example.com")
                .issuedAt(anHourAgo.minusSeconds(900))
                .expiresAt(anHourAgo)
                .claim("roles", List.of("CUSTOMER"))
                .build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        assertThat(mvc.get().uri("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void aCustomerTokenCannotCallAdminEndpoints() {
        String token = tokenFor(registeredCustomer());

        assertThat(mvc.get().uri("/api/v1/admin/ping").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("ACCESS_DENIED"));
    }

    private String registeredCustomer() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD))
                .exchange();
        return email;
    }

    private MockMvcTester.MockMvcRequestBuilder login(String email, String password) {
        return mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password));
    }

    private String tokenFor(String email) {
        byte[] body = login(email, PASSWORD).exchange().getResponse().getContentAsByteArray();
        return JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
