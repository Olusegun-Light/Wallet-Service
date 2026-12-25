package com.olusegunlight.wallet.balance;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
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

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BalanceTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void signingUpOpensALedgerWallet() {
        String email = uniqueEmail();
        register(email);

        UserAccount user = users.findByEmail(email).orElseThrow();
        assertThat(user.getLedgerAccountId()).isEqualTo("wallet:" + user.ledgerHandle());
        assertThat(ledger.hasAccount(user.getLedgerAccountId())).isTrue();
    }

    @Test
    void aCustomerSeesTheirBalanceFromTheLedger() {
        String email = uniqueEmail();
        register(email);
        ledger.deposit(users.findByEmail(email).orElseThrow().getLedgerAccountId(), "1250.50");

        assertThat(mvc.get().uri("/api/v1/me/balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("1250.50"))
                .hasPathSatisfying("$.currency", v -> v.assertThat().isEqualTo("NGN"));
    }

    @Test
    void aUserWithoutALedgerWalletGets404() {
        String email = uniqueEmail();
        register(email);
        UserAccount user = users.findByEmail(email).orElseThrow();
        user.attachLedgerAccount(null);
        users.save(user);

        assertThat(mvc.get().uri("/api/v1/me/balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("WALLET_NOT_FOUND"));
    }

    @Test
    void aCustomerCanReadTheirOwnBalanceById() {
        String email = uniqueEmail();
        register(email);
        UserAccount user = users.findByEmail(email).orElseThrow();
        ledger.deposit(user.getLedgerAccountId(), "40.00");

        assertThat(balanceOfUser(user.getId(), accessToken(email)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("40.00"));
    }

    @Test
    void aCustomerCannotReadSomeoneElsesBalance() {
        String bolaEmail = uniqueEmail();
        register(bolaEmail);
        String adaEmail = uniqueEmail();
        register(adaEmail);
        UUID bolaId = users.findByEmail(bolaEmail).orElseThrow().getId();

        assertThat(balanceOfUser(bolaId, accessToken(adaEmail)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void opsCanReadAnyCustomersBalance() {
        String customerEmail = uniqueEmail();
        register(customerEmail);
        UserAccount customer = users.findByEmail(customerEmail).orElseThrow();
        ledger.deposit(customer.getLedgerAccountId(), "7.25");
        String opsEmail = "ops-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(opsEmail, passwordEncoder.encode(PASSWORD), "Staff Member", Role.OPS));

        assertThat(balanceOfUser(customer.getId(), accessToken(opsEmail)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("7.25"));
    }

    @Test
    void withoutATokenIs401() {
        assertThat(mvc.get().uri("/api/v1/me/balance")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MockMvcTester.MockMvcRequestBuilder balanceOfUser(UUID userId, String token) {
        return mvc.get().uri("/api/v1/users/{id}/balance", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private void register(String email) {
        mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD))
                .exchange();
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

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }
}
