package com.olusegunlight.wallet.outbox;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.outbox.entity.OutboxEvent;
import com.olusegunlight.wallet.outbox.entity.OutboxStatus;
import com.olusegunlight.wallet.outbox.job.OutboxRelay;
import com.olusegunlight.wallet.outbox.repository.OutboxEventRepository;
import com.olusegunlight.wallet.outbox.service.OutboxService;
import com.olusegunlight.wallet.payment.FakePaymentProvider;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import com.olusegunlight.wallet.payment.service.CreditPaymentHandler;
import com.olusegunlight.wallet.support.MutableClock;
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
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OutboxTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OutboxRelay relay;

    @Autowired
    OutboxService outbox;

    @Autowired
    OutboxEventRepository events;

    @Autowired
    PaymentIntentRepository payments;

    @Autowired
    UserAccountRepository users;

    @Autowired
    FakePaymentProvider provider;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    MutableClock clock;

    @Autowired
    TransactionTemplate transaction;

    @AfterEach
    void resetTheWorld() {
        provider.repair();
        ledger.repair();
        clock.reset();
    }

    @Test
    void aSuccessfulPaymentLeavesACreditInTheOutboxAndTheRelayNeverCreditsTwice() {
        String email = customer();
        PaymentIntent payment = paidPayment(email);

        assertThat(webhookFor(payment)).hasStatusOk();
        assertThat(creditEventFor(payment).getStatus()).isEqualTo(OutboxStatus.PENDING);

        relay.relay();

        assertThat(creditEventFor(payment).getStatus()).isEqualTo(OutboxStatus.DONE);
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void aPaymentConfirmedWhileTheLedgerWasDownIsCreditedWithoutAnyoneAsking() {
        String email = customer();
        PaymentIntent payment = paidPayment(email);
        ledger.breakWith(new LedgerUnavailableException("ledger down"));

        assertThat(webhookFor(payment)).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
        PaymentIntent stuck = payments.findById(payment.getId()).orElseThrow();
        assertThat(stuck.getStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(stuck.isCredited()).isFalse();

        ledger.repair();
        relay.relay();

        assertThat(payments.findById(payment.getId()).orElseThrow().isCredited()).isTrue();
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void aFailedAttemptIsRetriedLaterNotStraightAway() {
        String email = customer();
        PaymentIntent payment = paidPayment(email);
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        webhookFor(payment).exchange();

        relay.relay();
        OutboxEvent failed = creditEventFor(payment);
        assertThat(failed.getAttempts()).isEqualTo(1);
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failed.getLastError()).contains("ledger down");

        ledger.repair();
        relay.relay();
        assertThat(creditEventFor(payment).getAttempts()).isEqualTo(1);
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("0.00");

        clock.setTo(Instant.now().plus(Duration.ofMinutes(2)));
        relay.relay();
        assertThat(creditEventFor(payment).getStatus()).isEqualTo(OutboxStatus.DONE);
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void anEventNobodyHandlesIsRecordedAsAFailure() {
        UUID aggregateId = UUID.randomUUID();
        transaction.executeWithoutResult(status -> outbox.enqueue("test.unknown", aggregateId));

        relay.relay();

        OutboxEvent event = events.findByTypeAndAggregateId("test.unknown", aggregateId).getFirst();
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).isEqualTo("No handler for type test.unknown");
    }

    @Test
    void afterTooManyAttemptsTheEventIsDeadAndLeftForAHuman() {
        UUID aggregateId = UUID.randomUUID();
        transaction.executeWithoutResult(status -> outbox.enqueue("test.flaky", aggregateId));
        UUID eventId = events.findByTypeAndAggregateId("test.flaky", aggregateId).getFirst().getId();

        for (int attempt = 1; attempt <= 10; attempt++) {
            outbox.markFailed(eventId, "still broken");
        }

        OutboxEvent event = events.findById(eventId).orElseThrow();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD);
        assertThat(event.getAttempts()).isEqualTo(10);
    }

    @Test
    void enqueueingOutsideATransactionIsRefused() {
        assertThatThrownBy(() -> outbox.enqueue("test.lonely", UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private OutboxEvent creditEventFor(PaymentIntent payment) {
        return events.findByTypeAndAggregateId(CreditPaymentHandler.TYPE, payment.getId()).getFirst();
    }

    private PaymentIntent paidPayment(String email) {
        String body = bodyOf(mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "5000.00"}
                        """)
                .exchange());
        PaymentIntent payment = payments.findById(UUID.fromString(JsonPath.read(body, "$.id"))).orElseThrow();
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");
        return payment;
    }

    private MockMvcTester.MockMvcRequestBuilder webhookFor(PaymentIntent payment) {
        return mvc.post().uri("/api/v1/webhooks/flutterwave")
                .header("verif-hash", "test-webhook-hash")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"event": "charge.completed", "data": {"tx_ref": "%s", "status": "successful"}}
                        """.formatted(payment.getReference()));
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
