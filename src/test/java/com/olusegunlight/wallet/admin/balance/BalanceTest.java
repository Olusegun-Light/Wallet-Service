package com.olusegunlight.wallet.balance;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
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

        assertThat(mvc.get().uri("/api/v1/me/balance").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email)))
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

        assertThat(mvc.get().uri("/api/v1/me/balance").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("WALLET_NOT_FOUND"));
    }

    @Test
    void withoutATokenIs401() {
        assertThat(mvc.get().uri("/api/v1/me/balance")).hasStatus(HttpStatus.UNAUTHORIZED);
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
