package com.olusegunlight.wallet.user;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserAccessTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void aCustomerCanReadTheirOwnProfile() {
        String email = uniqueEmail();
        String id = idOf(register(email));

        assertThat(getUser(id, accessToken(email)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.email", v -> v.assertThat().isEqualTo(email));
    }

    @Test
    void aCustomerCannotReadSomeoneElsesProfile() {
        String adaEmail = uniqueEmail();
        register(adaEmail);
        String bolaId = idOf(register(uniqueEmail()));

        assertThat(getUser(bolaId, accessToken(adaEmail)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void someoneElsesIdLooksExactlyLikeAnIdThatDoesNotExist() {
        String adaEmail = uniqueEmail();
        register(adaEmail);
        String adaToken = accessToken(adaEmail);
        String bolaId = idOf(register(uniqueEmail()));

        MvcTestResult notYours = getUser(bolaId, adaToken).exchange();
        MvcTestResult missing = getUser(UUID.randomUUID().toString(), adaToken).exchange();

        assertThat(notYours.getResponse().getStatus()).isEqualTo(missing.getResponse().getStatus());
        assertThat(codeOf(notYours)).isEqualTo(codeOf(missing));
    }

    @Test
    void opsCanReadAnyCustomer() {
        String customerEmail = uniqueEmail();
        String customerId = idOf(register(customerEmail));

        assertThat(getUser(customerId, accessToken(staff(Role.OPS))))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.email", v -> v.assertThat().isEqualTo(customerEmail));
    }

    @Test
    void aCustomerCanRenameThemselves() {
        String email = uniqueEmail();
        String id = idOf(register(email));

        assertThat(rename(id, accessToken(email), "Ada Obi-Bello"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.fullName", v -> v.assertThat().isEqualTo("Ada Obi-Bello"));
    }

    @Test
    void nobodyElseCanRenameYouNotEvenOps() {
        String bolaId = idOf(register(uniqueEmail()));
        String adaEmail = uniqueEmail();
        register(adaEmail);

        assertThat(rename(bolaId, accessToken(adaEmail), "Hacked"))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(rename(bolaId, accessToken(staff(Role.OPS)), "Hacked"))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(users.findById(UUID.fromString(bolaId)).orElseThrow().getFullName()).isEqualTo("Ada Obi");
    }

    @Test
    void withoutATokenIs401() {
        assertThat(mvc.get().uri("/api/v1/users/{id}", UUID.randomUUID()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MockMvcTester.MockMvcRequestBuilder getUser(String id, String token) {
        return mvc.get().uri("/api/v1/users/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockMvcTester.MockMvcRequestBuilder rename(String id, String token, String fullName) {
        return mvc.patch().uri("/api/v1/users/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "%s"}
                        """.formatted(fullName));
    }

    private String staff(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Staff Member", role));
        return email;
    }

    private String register(String email) {
        return bodyOf(mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD)).exchange());
    }

    private String accessToken(String email) {
        String body = bodyOf(mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD)).exchange());
        return JsonPath.read(body, "$.accessToken");
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private static String idOf(String userJson) {
        return JsonPath.read(userJson, "$.id");
    }

    private static String codeOf(MvcTestResult result) {
        return JsonPath.read(bodyOf(result), "$.code");
    }

    private static String bodyOf(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
