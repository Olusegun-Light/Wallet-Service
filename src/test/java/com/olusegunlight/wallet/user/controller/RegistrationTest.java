package com.olusegunlight.wallet.user.controller;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RegistrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Test
    void aNewCustomerCanRegisterAndThenSignIn() {
        String email = uniqueEmail();

        assertThat(register(email, PASSWORD))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.email", v -> v.assertThat().isEqualTo(email))
                .hasPathSatisfying("$.role", v -> v.assertThat().isEqualTo("CUSTOMER"))
                .doesNotHavePath("$.passwordHash");

        assertThat(mvc.get().uri("/api/v1/me").with(httpBasic(email, PASSWORD)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> v.assertThat().isEqualTo(email));
    }

    @Test
    void thePasswordIsStoredAsABcryptHash() {
        String email = uniqueEmail();
        register(email, PASSWORD).exchange();

        UserAccount saved = users.findByEmail(email).orElseThrow();
        assertThat(saved.getPasswordHash())
                .startsWith("{bcrypt}")
                .doesNotContain(PASSWORD);
    }

    @Test
    void theSameEmailCannotRegisterTwiceEvenInADifferentCase() {
        String email = uniqueEmail();
        register(email, PASSWORD).exchange();

        assertThat(register(email.toUpperCase(), PASSWORD))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void aShortPasswordIs400() {
        assertThat(register(uniqueEmail(), "short"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aWrongPasswordIs401() {
        String email = uniqueEmail();
        register(email, PASSWORD).exchange();

        assertThat(mvc.get().uri("/api/v1/me").with(httpBasic(email, "not-the-password")))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MockMvcTester.MockMvcRequestBuilder register(String email, String password) {
        return mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, password));
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
