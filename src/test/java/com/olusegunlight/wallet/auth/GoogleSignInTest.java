package com.olusegunlight.wallet.auth;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.auth.security.GoogleLoginSuccessHandler;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GoogleSignInTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    GoogleLoginSuccessHandler successHandler;

    @Autowired
    UserAccountRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void signingInStartsWithARedirectToGoogle() {
        assertThat(mvc.get().uri("/oauth2/authorization/google"))
                .hasStatus(HttpStatus.FOUND)
                .redirectedUrl()
                .startsWith("https://accounts.google.com/o/oauth2/v2/auth")
                .contains("client_id=test-google-client")
                .contains("scope=openid%20email%20profile")
                .contains("state=")
                .contains("redirect_uri=http://localhost/login/oauth2/code/google");
    }

    @Test
    void aNewGoogleUserGetsACustomerAccountAndAOneTimeCode() throws Exception {
        String email = "ada-" + UUID.randomUUID() + "@gmail.com";
        String subject = "google-" + UUID.randomUUID();

        String redirect = signInAs(subject, email, true);

        assertThat(redirect).startsWith("http://localhost:3000/auth/google/callback?code=");
        UserAccount user = users.findByGoogleSubject(subject).orElseThrow();
        assertThat(user.getEmail()).isEqualTo(email);
        assertThat(user.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(user.getFullName()).isEqualTo("Ada Obi");
    }

    @Test
    void theCodeBuysTokensExactlyOnce() throws Exception {
        String code = codeFrom(signInAs("google-" + UUID.randomUUID(), "ada-" + UUID.randomUUID() +
                "@gmail.com", true));

        assertThat(exchange(code)).hasStatusOk()
                .bodyJson().extractingPath("$.tokenType").isEqualTo("Bearer");
        assertThat(exchange(code)).hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().extractingPath("$.code").isEqualTo("INVALID_LOGIN_CODE");
    }

    @Test
    void theCodeLivesForAMinuteAtMost() throws Exception {
        String code = codeFrom(signInAs("google-" + UUID.randomUUID(), "ada-" + UUID.randomUUID()
                + "@gmail.com", true));

        assertThat(redis.getExpire("google-login:" + code, TimeUnit.SECONDS)).isBetween(1L, 60L);
    }

    @Test
    void anExistingPasswordCustomerIsLinkedByVerifiedEmail() throws Exception {
        String email = "bola-" + UUID.randomUUID() + "@gmail.com";
        UserAccount existing = users.save(new UserAccount(email, passwordEncoder.encode("correct-horse-battery"),
                "Bola Ade", Role.CUSTOMER));
        String subject = "google-" + UUID.randomUUID();

        signInAs(subject, email.toUpperCase(), true);

        assertThat(users.findByGoogleSubject(subject).orElseThrow().getId()).isEqualTo(existing.getId());
    }

    @Test
    void aReturningGoogleUserIsFoundBySubjectEvenIfTheirEmailChanged() throws Exception {
        String subject = "google-" + UUID.randomUUID();
        signInAs(subject, "old-" + UUID.randomUUID() + "@gmail.com", true);
        UUID firstId = users.findByGoogleSubject(subject).orElseThrow().getId();

        signInAs(subject, "new-" + UUID.randomUUID() + "@gmail.com", true);

        assertThat(users.findByGoogleSubject(subject).orElseThrow().getId()).isEqualTo(firstId);
    }

    @Test
    void anUnverifiedGoogleEmailIsRefused() throws Exception {
        String email = "eve-" + UUID.randomUUID() + "@example.com";

        String redirect = signInAs("google-" + UUID.randomUUID(), email, false);

        assertThat(redirect).isEqualTo("http://localhost:3000/auth/google/error?error=email_not_verified");
        assertThat(users.findByEmail(email)).isEmpty();
    }

    @Test
    void staffCannotSignInWithGoogle() throws Exception {
        String email = "ops-" + UUID.randomUUID() + "@gmail.com";
        users.save(new UserAccount(email, passwordEncoder.encode("correct-horse-battery"), "Ops Person", Role.OPS));

        String redirect = signInAs("google-" + UUID.randomUUID(), email, true);

        assertThat(redirect).isEqualTo("http://localhost:3000/auth/google/error?error=staff_must_use_password");
        assertThat(users.findByEmail(email).orElseThrow().getGoogleSubject()).isNull();
    }

    @Test
    void aCustomerPromotedToStaffLosesGoogleSignIn() throws Exception {
        String subject = "google-" + UUID.randomUUID();
        signInAs(subject, "cara-" + UUID.randomUUID() + "@gmail.com", true);
        UserAccount cara = users.findByGoogleSubject(subject).orElseThrow();
        cara.changeRole(Role.ADMIN);
        users.save(cara);

        String redirect = signInAs(subject, cara.getEmail(), true);

        assertThat(redirect).endsWith("error=staff_must_use_password");
    }

    @Test
    void anUnknownCodeIsRejected() {
        assertThat(exchange("not-a-real-code")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private String signInAs(String subject, String email, boolean emailVerified) throws Exception {
        OidcIdToken idToken = OidcIdToken.withTokenValue("id-token")
                .subject(subject)
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .claim("name", "Ada Obi")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        OidcUser google = new DefaultOidcUser(List.of(), idToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                new OAuth2AuthenticationToken(google, google.getAuthorities(), "google"));

        return response.getRedirectedUrl();
    }

    private static String codeFrom(String redirect) {
        return UriComponentsBuilder.fromUriString(redirect).build().getQueryParams().getFirst("code");
    }

    private MockMvcTester.MockMvcRequestBuilder exchange(String code) {
        return mvc.post().uri("/api/v1/auth/google/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "%s"}
                        """.formatted(code));
    }
}
