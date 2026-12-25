package com.olusegunlight.wallet.auth;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginThrottleTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    TestUsers testUsers;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void afterFiveWrongPasswordsEvenTheRightOneIsRefused() {
        String email = testUsers.newCustomer();
        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(login(email, "wrong-password")).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        MvcTestResult refused = login(email, TestUsers.PASSWORD).exchange();
        assertThat(refused).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .bodyJson().extractingPath("$.code").isEqualTo("TOO_MANY_LOGIN_ATTEMPTS");
        assertThat(Long.parseLong(refused.getResponse().getHeader(HttpHeaders.RETRY_AFTER))).isBetween(1L, 900L);
    }

    @Test
    void aSuccessfulLoginWipesTheSlateClean() {
        String email = testUsers.newCustomer();
        for (int attempt = 1; attempt <= 4; attempt++) {
            login(email, "wrong-password").exchange();
        }
        assertThat(login(email, TestUsers.PASSWORD)).hasStatusOk();

        for (int attempt = 1; attempt <= 4; attempt++) {
            login(email, "wrong-password").exchange();
        }
        assertThat(login(email, TestUsers.PASSWORD)).hasStatusOk();
    }

    @Test
    void theCounterExpiresOnItsOwn() {
        String email = testUsers.newCustomer();

        login(email, "wrong-password").exchange();

        Long secondsLeft = redis.getExpire("login-failures:" + email, TimeUnit.SECONDS);
        assertThat(secondsLeft).isBetween(1L, 900L);
    }

    @Test
    void attemptsAreCountedPerEmailIgnoringCase() {
        String email = testUsers.newCustomer();
        for (int attempt = 1; attempt <= 5; attempt++) {
            login(email.toUpperCase(), "wrong-password").exchange();
        }

        assertThat(login(email, TestUsers.PASSWORD)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(login(testUsers.newCustomer(), TestUsers.PASSWORD)).hasStatusOk();
    }

    private MockMvcTester.MockMvcRequestBuilder login(String email, String password) {
        return mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password));
    }

}
