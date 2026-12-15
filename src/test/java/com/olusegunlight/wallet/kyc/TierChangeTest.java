package com.olusegunlight.wallet.kyc;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.user.entity.KycTier;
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
class TierChangeTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void opsRequestsAndAnAdminApprovesTheTierChange() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String requestId = idOf(request(tokenFor(Role.OPS), customer, "TIER_2"));

        assertThat(approve(tokenFor(Role.ADMIN), requestId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("APPROVED"));
        assertThat(tierOf(customer)).isEqualTo(KycTier.TIER_2);
    }

    @Test
    void aRequestChangesNothingUntilItIsApproved() {
        UUID customer = userWithRole(Role.CUSTOMER);

        assertThat(request(tokenFor(Role.OPS), customer, "TIER_3"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("PENDING"));
        assertThat(tierOf(customer)).isEqualTo(KycTier.TIER_1);
    }

    @Test
    void anAdminCannotApproveTheirOwnRequest() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String adminToken = tokenFor(Role.ADMIN);
        String requestId = idOf(request(adminToken, customer, "TIER_2"));

        assertThat(approve(adminToken, requestId))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("CANNOT_APPROVE_OWN_REQUEST"));
        assertThat(tierOf(customer)).isEqualTo(KycTier.TIER_1);
    }

    @Test
    void opsCannotApprove() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String requestId = idOf(request(tokenFor(Role.OPS), customer, "TIER_2"));

        assertThat(approve(tokenFor(Role.OPS), requestId)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void anApprovedRequestCannotBeApprovedAgain() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String requestId = idOf(request(tokenFor(Role.OPS), customer, "TIER_2"));
        approve(tokenFor(Role.ADMIN), requestId).exchange();

        assertThat(approve(tokenFor(Role.ADMIN), requestId))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("REQUEST_ALREADY_DECIDED"));
    }

    @Test
    void aUserCanOnlyHaveOnePendingRequest() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String opsToken = tokenFor(Role.OPS);
        request(opsToken, customer, "TIER_2").exchange();

        assertThat(request(opsToken, customer, "TIER_3"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("REQUEST_ALREADY_PENDING"));
    }

    @Test
    void customersCannotRequestTierChanges() {
        UUID customer = userWithRole(Role.CUSTOMER);

        assertThat(request(tokenFor(Role.CUSTOMER), customer, "TIER_3")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void aRejectedRequestLeavesTheTierAloneAndFreesTheSlot() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String opsToken = tokenFor(Role.OPS);
        String requestId = idOf(request(opsToken, customer, "TIER_3"));

        assertThat(reject(tokenFor(Role.ADMIN), requestId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("REJECTED"));
        assertThat(tierOf(customer)).isEqualTo(KycTier.TIER_1);
        assertThat(request(opsToken, customer, "TIER_2")).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aRejectedRequestCannotBeApproved() {
        UUID customer = userWithRole(Role.CUSTOMER);
        String requestId = idOf(request(tokenFor(Role.OPS), customer, "TIER_3"));
        reject(tokenFor(Role.ADMIN), requestId).exchange();

        assertThat(approve(tokenFor(Role.ADMIN), requestId))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("REQUEST_ALREADY_DECIDED"));
        assertThat(tierOf(customer)).isEqualTo(KycTier.TIER_1);
    }

    private MockMvcTester.MockMvcRequestBuilder reject(String token, String requestId) {
        return mvc.post().uri("/api/v1/admin/tier-requests/{id}/reject", requestId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockMvcTester.MockMvcRequestBuilder request(String token, UUID userId, String tier) {
        return mvc.post().uri("/api/v1/admin/tier-requests")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"userId": "%s", "tier": "%s"}
                        """.formatted(userId, tier));
    }

    private MockMvcTester.MockMvcRequestBuilder approve(String token, String requestId) {
        return mvc.post().uri("/api/v1/admin/tier-requests/{id}/approve", requestId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private UUID userWithRole(Role role) {
        return users.save(new UserAccount(emailFor(role), passwordEncoder.encode(PASSWORD), "Test User", role))
                .getId();
    }

    private String tokenFor(Role role) {
        String email = emailFor(role);
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Test User", role));
        return JsonPath.read(bodyOf(mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD))
                .exchange()), "$.accessToken");
    }

    private KycTier tierOf(UUID userId) {
        return users.findById(userId).orElseThrow().getKycTier();
    }

    private String idOf(MockMvcTester.MockMvcRequestBuilder request) {
        return JsonPath.read(bodyOf(request.exchange()), "$.id");
    }

    private static String emailFor(Role role) {
        return role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
    }

    private static String bodyOf(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
