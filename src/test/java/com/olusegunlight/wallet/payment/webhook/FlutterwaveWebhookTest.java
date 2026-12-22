package com.olusegunlight.wallet.payment.webhook;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.payment.FakePaymentProvider;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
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
class FlutterwaveWebhookTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String HASH = "test-webhook-hash";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PaymentIntentRepository payments;

    @Autowired
    UserAccountRepository users;

    @Autowired
    FakePaymentProvider provider;

    @Autowired
    InMemoryLedgerGateway ledger;

    @AfterEach
    void repairTheFakes() {
        provider.repair();
        ledger.repair();
    }

    @Test
    void aWebhookWithoutTheRightHashIsRejected() {
        assertThat(webhook(null, "charge.completed", "pay_anything")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(webhook("not-the-hash", "charge.completed", "pay_anything")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aGenuineWebhookCompletesAndCreditsThePayment() {
        String email = customer();
        PaymentIntent payment = startPayment(email, "5000.00");
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        assertThat(webhook(HASH, "charge.completed", payment.getReference())).hasStatusOk();

        PaymentIntent stored = payments.findById(payment.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(stored.isCredited()).isTrue();
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void theWebhookIsNotTrustedOnItsOwnTheProviderIsAskedAgain() {
        String email = customer();
        PaymentIntent payment = startPayment(email, "5000.00");

        assertThat(webhook(HASH, "charge.completed", payment.getReference())).hasStatusOk();

        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("0.00");
    }

    @Test
    void duplicateWebhooksCreditOnce() {
        String email = customer();
        PaymentIntent payment = startPayment(email, "5000.00");
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        webhook(HASH, "charge.completed", payment.getReference()).exchange();
        webhook(HASH, "charge.completed", payment.getReference()).exchange();
        webhook(HASH, "charge.completed", payment.getReference()).exchange();

        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void aWebhookForAnUnknownReferenceIsAcknowledgedAndIgnored() {
        assertThat(webhook(HASH, "charge.completed", "pay_not_ours")).hasStatusOk();
    }

    @Test
    void ifTheLedgerIsDownTheWebhookFailsSoFlutterwaveRetriesIt() {
        String email = customer();
        PaymentIntent payment = startPayment(email, "5000.00");
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");
        ledger.breakWith(new LedgerUnavailableException("ledger down"));

        assertThat(webhook(HASH, "charge.completed", payment.getReference()))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE);

        ledger.repair();
        assertThat(webhook(HASH, "charge.completed", payment.getReference())).hasStatusOk();
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    private MockMvcTester.MockMvcRequestBuilder webhook(String hash, String event, String reference) {
        MockMvcTester.MockMvcRequestBuilder request = mvc.post().uri("/api/v1/webhooks/flutterwave")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"event": "%s",
                         "data": {"id": 285959875, "tx_ref": "%s", "status": "successful",
                                  "amount": 5000, "currency": "NGN"}}
                        """.formatted(event, reference));
        return hash == null ? request : request.header("verif-hash", hash);
    }

    private PaymentIntent startPayment(String email, String amount) {
        String body = bodyOf(mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "%s"}
                        """.formatted(amount))
                .exchange());
        return payments.findById(UUID.fromString(JsonPath.read(body, "$.id"))).orElseThrow();
    }

    private String walletOf(String email) {
        return users.findByEmail(email).orElseThrow().getLedgerAccountId();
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
