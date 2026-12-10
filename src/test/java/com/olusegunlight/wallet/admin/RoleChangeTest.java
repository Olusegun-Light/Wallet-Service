package com.olusegunlight.wallet.admin;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RoleChangeTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    UserService userService;

    @Test
    void anAdminCanPromoteACustomerToOps() {
        String adminToken = accessToken(staff(Role.ADMIN));
        String customerId = idOf(registeredCustomer());

        assertThat(changeRole(adminToken, customerId, "OPS"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.role", v -> v.assertThat().isEqualTo("OPS"));
    }

    @Test
    void opsCanEnterTheAdminAreaButCannotChangeRoles() {
        String opsToken = accessToken(staff(Role.OPS));
        String customerId = idOf(registeredCustomer());

        assertThat(mvc.get().uri("/api/v1/admin/ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + opsToken))
                .hasStatusOk();
        assertThat(changeRole(opsToken, customerId, "ADMIN"))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("ACCESS_DENIED"));
    }

    @Test
    void changingTheRoleOfAnUnknownUserIs404() {
        String adminToken = accessToken(staff(Role.ADMIN));

        assertThat(changeRole(adminToken, UUID.randomUUID().toString(), "OPS"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void aPromotedUserKeepsTheOldRoleUntilTheyRefresh() {
        String adminToken = accessToken(staff(Role.ADMIN));
        String email = "user-" + UUID.randomUUID() + "@example.com";
        String customerId = idOf(register(email));
        String loginBody = login(email);
        String oldAccessToken = JsonPath.read(loginBody, "$.accessToken");
        String refreshToken = JsonPath.read(loginBody, "$.refreshToken");

        changeRole(adminToken, customerId, "OPS").exchange();

        assertThat(mvc.get().uri("/api/v1/admin/ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldAccessToken))
                .hasStatus(HttpStatus.FORBIDDEN);

        String newAccessToken = JsonPath.read(bodyOf(mvc.post().uri("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken": "%s"}
                        """.formatted(refreshToken))), "$.accessToken");

        assertThat(mvc.get().uri("/api/v1/admin/ping").header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
                .hasStatusOk();
    }

    @Test
    void anAdminCannotChangeTheirOwnRole() {
        String adminEmail = staff(Role.ADMIN);
        String adminId = users.findByEmail(adminEmail).orElseThrow().getId().toString();

        assertThat(changeRole(accessToken(adminEmail), adminId, "CUSTOMER"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("CANNOT_CHANGE_OWN_ROLE"));
        assertThat(users.findById(UUID.fromString(adminId)).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @WithMockUser(roles = "OPS")
    void theServiceRefusesOpsEvenWithoutHttp() {
        UUID anyId = UUID.randomUUID();

        assertThatThrownBy(() -> userService.changeRole(anyId, Role.ADMIN, "someone@example.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void theServiceRefusesWhenNobodyIsSignedIn() {
        UUID anyId = UUID.randomUUID();

        assertThatThrownBy(() -> userService.changeRole(anyId, Role.ADMIN, "someone@example.com"))
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    private String staff(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Staff Member", role));
        return email;
    }

    private String registeredCustomer() {
        return register("user-" + UUID.randomUUID() + "@example.com");
    }

    private String register(String email) {
        return bodyOf(mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD)));
    }

    private String login(String email) {
        return bodyOf(mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD)));
    }

    private String accessToken(String email) {
        return JsonPath.read(login(email), "$.accessToken");
    }

    private MockMvcTester.MockMvcRequestBuilder changeRole(String token, String userId, String role) {
        return mvc.put().uri("/api/v1/admin/users/{id}/role", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "%s"}
                        """.formatted(role));
    }

    private static String idOf(String userJson) {
        return JsonPath.read(userJson, "$.id");
    }

    private static String bodyOf(MockMvcTester.MockMvcRequestBuilder request) {
        byte[] body = request.exchange().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }
}
