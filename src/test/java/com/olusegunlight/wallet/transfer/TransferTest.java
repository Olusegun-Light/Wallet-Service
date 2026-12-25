package com.olusegunlight.wallet.transfer;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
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
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TransferTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Test
    void aCustomerCanSendMoneyToAnotherCustomer() {
        String ada = fundedCustomer("1000.00");
        String bola = customer();

        assertThat(send(accessToken(ada), "key-1", bola, "100.00"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("100.00"));

        assertThat(ledger.balance(walletOf(ada))).isEqualByComparingTo("875.00");
        assertThat(ledger.balance(walletOf(bola))).isEqualByComparingTo("100.00");
    }

    @Test
    void retryingWithTheSameKeySendsTheMoneyOnce() {
        String ada = fundedCustomer("1000.00");
        String bola = customer();
        String token = accessToken(ada);

        MvcTestResult first = send(token, "key-1", bola, "100.00").exchange();
        MvcTestResult retry = send(token, "key-1", bola, "100.00").exchange();

        assertThat(retry).headers().hasValue("Idempotent-Replayed", "true");
        assertThat(JsonPath.<String>read(bodyOf(retry), "$.id")).isEqualTo(JsonPath.read(bodyOf(first), "$.id"));
        assertThat(ledger.balance(walletOf(ada))).isEqualByComparingTo("875.00");
    }

    @Test
    void reusingAKeyForADifferentTransferIs422() {
        String ada = fundedCustomer("1000.00");
        String bola = customer();
        String token = accessToken(ada);
        send(token, "key-1", bola, "100.00").exchange();

        assertThat(send(token, "key-1", bola, "999.00"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void keysAreScopedToTheSender() {
        String ada = fundedCustomer("1000.00");
        String bola = fundedCustomer("1000.00");
        String chidi = customer();

        assertThat(send(accessToken(ada), "same-key", chidi, "100.00")).hasStatus(HttpStatus.CREATED);
        assertThat(send(accessToken(bola), "same-key", chidi, "50.00"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("50.00"));
        assertThat(ledger.balance(walletOf(chidi))).isEqualByComparingTo("150.00");
    }

    @Test
    void notEnoughMoneyIs422InsufficientFunds() {
        String ada = fundedCustomer("100.00");
        String bola = customer();

        assertThat(send(accessToken(ada), "key-1", bola, "90.00"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INSUFFICIENT_FUNDS"));
    }

    @Test
    void anUnknownRecipientIs404() {
        String ada = fundedCustomer("100.00");

        assertThat(send(accessToken(ada), "key-1", "nobody-" + UUID.randomUUID() + "@example.com", "10.00"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("RECIPIENT_NOT_FOUND"));
    }

    @Test
    void aTransferWithoutAnIdempotencyKeyIs400() {
        String ada = fundedCustomer("100.00");

        assertThat(mvc.post().uri("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(ada))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recipientEmail": "someone@example.com", "amount": "10.00"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void customersSeeTheirOwnTransfersNewestFirst() {
        String ada = fundedCustomer("1000.00");
        String bola = fundedCustomer("1000.00");
        String chidi = customer();
        String adaToken = accessToken(ada);
        send(adaToken, "key-1", chidi, "10.00").exchange();
        send(adaToken, "key-2", chidi, "20.00").exchange();
        send(accessToken(bola), "key-1", chidi, "30.00").exchange();

        assertThat(mvc.get().uri("/api/v1/transfers").header(HttpHeaders.AUTHORIZATION, "Bearer " + adaToken))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> v.assertThat().isEqualTo(2))
                .hasPathSatisfying("$[0].amount", v -> v.assertThat().isEqualTo("20.00"))
                .hasPathSatisfying("$[1].amount", v -> v.assertThat().isEqualTo("10.00"));
    }

    @Test
    void aCustomerWithNoTransfersGetsAnEmptyList() {
        assertThat(mvc.get().uri("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(customer())))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> v.assertThat().isEqualTo(0));
    }

    @Test
    void sendingToYourselfIs422() {
        String ada = fundedCustomer("100.00");

        assertThat(send(accessToken(ada), "key-1", ada, "10.00"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("CANNOT_SEND_TO_SELF"));
    }

    @Test
    void aRejectedTransferShowsUpAsFailedAndDoesNotUseUpTheDailyLimit() {
        String ada = fundedCustomer("100.00");
        String bola = customer();
        String token = accessToken(ada);
        send(token, "too-much", bola, "5000.00").exchange();

        assertThat(mvc.get().uri("/api/v1/transfers").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$[0].status", v -> v.assertThat().isEqualTo("FAILED"))
                .hasPathSatisfying("$[0].failureCode", v -> v.assertThat().isEqualTo("INSUFFICIENT_FUNDS"));
        assertThat(mvc.get().uri("/api/v1/me/limits").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.sentToday", v -> v.assertThat().isEqualTo("0"));
    }

    @Test
    void aUuidIdempotencyKeyWorks() {
        String ada = fundedCustomer("1000.00");

        assertThat(send(accessToken(ada), UUID.randomUUID().toString(), customer(), "100.00"))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void anIdempotencyKeyLongerThan100CharactersIs400() {
        String ada = fundedCustomer("1000.00");

        assertThat(send(accessToken(ada), "k".repeat(101), customer(), "100.00"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("INVALID_IDEMPOTENCY_KEY"));
    }

    @Test
    void theEleventhTransferInAMinuteIsRefused() {
        String ada = fundedCustomer("1000.00");
        String bola = customer();
        String token = accessToken(ada);
        for (int i = 1; i <= 10; i++) {
            assertThat(send(token, "rate-" + i, bola, "1.00")).hasStatus(HttpStatus.CREATED);
        }

        assertThat(send(token, "rate-11", bola, "1.00"))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .hasHeader(HttpHeaders.RETRY_AFTER, "60")
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("TOO_MANY_TRANSFERS"));
    }

    @Test
    void oneCustomersLimitDoesNotAffectAnother() {
        String ada = fundedCustomer("1000.00");
        String bola = fundedCustomer("1000.00");
        String adaToken = accessToken(ada);
        for (int i = 1; i <= 11; i++) {
            send(adaToken, "flood-" + i, bola, "1.00").exchange();
        }

        assertThat(send(accessToken(bola), "calm-1", ada, "1.00")).hasStatus(HttpStatus.CREATED);
    }

    private MockMvcTester.MockMvcRequestBuilder send(String token, String key, String recipientEmail, String amount) {
        return mvc.post().uri("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recipientEmail": "%s", "amount": "%s"}
                        """.formatted(recipientEmail, amount));
    }

    private String fundedCustomer(String amount) {
        String email = customer();
        ledger.deposit(walletOf(email), amount);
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

    private String walletOf(String email) {
        return users.findByEmail(email).orElseThrow().getLedgerAccountId();
    }

    private String accessToken(String email) {
        return JsonPath.read(bodyOf(mvc.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD))
                .exchange()), "$.accessToken");
    }

    private static String bodyOf(MvcTestResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
