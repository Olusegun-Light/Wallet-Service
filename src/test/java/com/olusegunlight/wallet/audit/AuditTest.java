package com.olusegunlight.wallet.audit;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.audit.entity.AuditEvent;
import com.olusegunlight.wallet.audit.entity.AuditEvent.Outcome;
import com.olusegunlight.wallet.audit.repository.AuditEventRepository;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.CannotChangeOwnRoleException;
import com.olusegunlight.wallet.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuditTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    AuditEventRepository auditEvents;

    @Autowired
    UserService userService;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void aSuccessfulRoleChangeIsAudited() {
        String admin = staff(Role.ADMIN);
        String customerId = idOf(customer());

        changeRole(accessToken(admin), customerId, "OPS").exchange();

        assertThat(auditEvents.findByActorOrderByOccurredAtDesc(admin))
                .extracting(AuditEvent::getAction, AuditEvent::getOutcome, AuditEvent::getErrorType)
                .containsExactly(tuple("ROLE_CHANGE", Outcome.SUCCESS, null));
    }

    @Test
    void aFailedRoleChangeIsAuditedEvenThoughItsTransactionRolledBack() {
        String admin = staff(Role.ADMIN);
        String adminId = users.findByEmail(admin).orElseThrow().getId().toString();

        changeRole(accessToken(admin), adminId, "CUSTOMER").exchange();

        assertThat(auditEvents.findByActorOrderByOccurredAtDesc(admin))
                .extracting(AuditEvent::getAction, AuditEvent::getOutcome, AuditEvent::getErrorType)
                .containsExactly(tuple("ROLE_CHANGE", Outcome.FAILURE, "CannotChangeOwnRoleException"));
    }

    @Test
    void aDeniedRoleChangeIsAudited() {
        String ops = staff(Role.OPS);
        String customerId = idOf(customer());

        changeRole(accessToken(ops), customerId, "ADMIN").exchange();

        assertThat(auditEvents.findByActorOrderByOccurredAtDesc(ops))
                .extracting(AuditEvent::getAction, AuditEvent::getOutcome, AuditEvent::getErrorType)
                .containsExactly(tuple("ROLE_CHANGE", Outcome.FAILURE, "AuthorizationDeniedException"));
    }

    @Test
    void aRejectedTransferIsAudited() {
        String ada = customer();
        String bola = customer();

        mvc.post().uri("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(ada))
                .header("Idempotency-Key", "k1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recipientEmail": "%s", "amount": "10.00"}
                        """.formatted(bola))
                .exchange();

        assertThat(auditEvents.findByActorOrderByOccurredAtDesc(ada))
                .extracting(AuditEvent::getAction, AuditEvent::getOutcome, AuditEvent::getErrorType)
                .containsExactly(tuple("TRANSFER_SEND", Outcome.FAILURE, "LedgerRejectedException"));
    }

    @Test
    @WithMockUser(username = "auditor@example.com", roles = "ADMIN")
    void theAuditSurvivesWhenTheCallersTransactionRollsBack() {
        String customer = staff(Role.CUSTOMER);
        UUID customerId = users.findByEmail(customer).orElseThrow().getId();

        transactionTemplate.executeWithoutResult(status -> {
            assertThatThrownBy(() -> userService.changeRole(customerId, Role.OPS, customer))
                    .isInstanceOf(CannotChangeOwnRoleException.class);
            status.setRollbackOnly();
        });

        assertThat(auditEvents.findByActorOrderByOccurredAtDesc("auditor@example.com"))
                .extracting(AuditEvent::getAction, AuditEvent::getOutcome)
                .containsExactly(tuple("ROLE_CHANGE", Outcome.FAILURE));
    }

    @Test
    void anAdminCanReadSomeonesAuditTrailNewestFirst() {
        String admin = staff(Role.ADMIN);
        String adminToken = accessToken(admin);
        String customerId = idOf(customer());
        changeRole(adminToken, customerId, "OPS").exchange();
        changeRole(adminToken, idOf(admin), "CUSTOMER").exchange();

        assertThat(mvc.get().uri("/api/v1/admin/audit-events?actor={actor}", admin)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> v.assertThat().isEqualTo(2))
                .hasPathSatisfying("$[0].outcome", v -> v.assertThat().isEqualTo("FAILURE"))
                .hasPathSatisfying("$[1].outcome", v -> v.assertThat().isEqualTo("SUCCESS"));
    }

    @Test
    void opsCannotReadTheAuditTrail() {
        String ops = staff(Role.OPS);

        assertThat(mvc.get().uri("/api/v1/admin/audit-events?actor={actor}", ops)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(ops)))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    private MockMvcTester.MockMvcRequestBuilder changeRole(String token, String userId, String role) {
        return mvc.put().uri("/api/v1/admin/users/{id}/role", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "%s"}
                        """.formatted(role));
    }

    private String staff(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Staff Member", role));
        return email;
    }

    private String customer() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD))
                .exchange();
        return email;
    }

    private String idOf(String email) {
        return users.findByEmail(email).orElseThrow().getId().toString();
    }

    private String accessToken(String email) {
        byte[] body = mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD))
                .exchange().getResponse().getContentAsByteArray();
        return JsonPath.read(new String(body, StandardCharsets.UTF_8), "$.accessToken");
    }
}
