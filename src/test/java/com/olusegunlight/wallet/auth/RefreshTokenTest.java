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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RefreshTokenTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void aRefreshTokenGetsYouANewPairOfTokens() {
        String email = registeredCustomer();
        String first = loginForRefreshToken(email);

        byte[] body = refresh(first).exchange().getResponse().getContentAsByteArray();
        String json = new String(body, StandardCharsets.UTF_8);
        String newAccessToken = JsonPath.read(json, "$.accessToken");
        String second = JsonPath.read(json, "$.refreshToken");

        assertThat(second).isNotEqualTo(first);
        assertThat(mvc.get().uri("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> v.assertThat().isEqualTo(email));
    }

    @Test
    void reusingAnOldRefreshTokenRevokesTheWholeFamily() {
        String first = loginForRefreshToken(registeredCustomer());
        String second = refreshTokenFrom(refresh(first));

        assertThat(refresh(first))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_REFRESH_TOKEN"));

        assertThat(refresh(second)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anUnknownRefreshTokenIs401() {
        assertThat(refresh("not-a-real-token")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anExpiredRefreshTokenIs401() {
        String email = registeredCustomer();
        String token = loginForRefreshToken(email);
        jdbc.update("""
                update refresh_tokens set expires_at = now() - interval '1 minute'
                where user_id = (select id from users where email = ?)
                """, email);

        assertThat(refresh(token)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void theDatabaseStoresOnlyAHashOfTheToken() {
        String email = registeredCustomer();
        String token = loginForRefreshToken(email);

        List<String> stored = jdbc.queryForList("""
                select token_hash from refresh_tokens
                where user_id = (select id from users where email = ?)
                """, String.class, email);

        assertThat(stored).hasSize(1);
        assertThat(stored.getFirst()).hasSize(64).isNotEqualTo(token);
    }

    @Test
    void afterLogoutTheRefreshTokenNoLongerWorks() {
        String token = loginForRefreshToken(registeredCustomer());

        assertThat(logout(token)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(refresh(token)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loggingOutWithAnUnknownTokenStillReturns204() {
        assertThat(logout("not-a-real-token")).hasStatus(HttpStatus.NO_CONTENT);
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

    private String loginForRefreshToken(String email) {
        return refreshTokenFrom(mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD)));
    }

    private MockMvcTester.MockMvcRequestBuilder refresh(String refreshToken) {
        return mvc.post().uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken": "%s"}
                        """.formatted(refreshToken));
    }

    private MockMvcTester.MockMvcRequestBuilder logout(String refreshToken) {
        return mvc.post().uri("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken": "%s"}
                        """.formatted(refreshToken));
    }

    private static String refreshTokenFrom(MockMvcTester.MockMvcRequestBuilder request) {
        byte[] body = request.exchange().getResponse().getContentAsByteArray();
        return JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.refreshToken");
    }
}
