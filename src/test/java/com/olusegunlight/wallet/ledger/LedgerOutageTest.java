package com.olusegunlight.wallet.ledger;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LedgerOutageTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @AfterEach
    void repairTheLedger() {
        ledger.repair();
    }

    @Test
    void signingUpStillWorksWhenTheLedgerIsDown() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        String email = uniqueEmail();

        assertThat(register(email)).hasStatus(HttpStatus.CREATED);

        UserAccount user = users.findByEmail(email).orElseThrow();
        assertThat(user.getLedgerAccountId()).isNull();
    }

    @Test
    void theBalanceIs503WhileTheLedgerIsDown() {
        String email = uniqueEmail();
        register(email).exchange();
        String token = accessToken(email);
        ledger.breakWith(new LedgerUnavailableException("ledger down"));

        MvcTestResult result = mvc.get().uri("/api/v1/me/balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange();

        assertThat(result).headers().hasValue(HttpHeaders.RETRY_AFTER, "30");
        assertThat(result)
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("LEDGER_UNAVAILABLE"));
    }

    @Test
    void aWalletMissedAtSignupCanBeOpenedLater() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        String email = uniqueEmail();
        register(email).exchange();
        ledger.repair();

        assertThat(ensureWallet(accessToken(email))).hasStatus(HttpStatus.NO_CONTENT);

        String ledgerAccountId = users.findByEmail(email).orElseThrow().getLedgerAccountId();
        assertThat(ledgerAccountId).isNotNull();
        assertThat(ledger.hasAccount(ledgerAccountId)).isTrue();
    }

    @Test
    void ensuringAWalletTwiceIsHarmless() {
        String email = uniqueEmail();
        register(email).exchange();
        String before = users.findByEmail(email).orElseThrow().getLedgerAccountId();
        String token = accessToken(email);

        assertThat(ensureWallet(token)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(ensureWallet(token)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(users.findByEmail(email).orElseThrow().getLedgerAccountId()).isEqualTo(before);
    }

    @Test
    void ensuringAWalletWhileTheLedgerIsDownIs503() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        String email = uniqueEmail();
        register(email).exchange();

        assertThat(ensureWallet(accessToken(email)))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("LEDGER_UNAVAILABLE"));
    }

    private MockMvcTester.MockMvcRequestBuilder ensureWallet(String token) {
        return mvc.put().uri("/api/v1/me/wallet").header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockMvcTester.MockMvcRequestBuilder register(String email) {
        return mvc.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "fullName": "Ada Obi"}
                        """.formatted(email, PASSWORD));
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
