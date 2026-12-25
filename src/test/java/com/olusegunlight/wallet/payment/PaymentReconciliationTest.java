package com.olusegunlight.wallet.payment;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.provider.PaymentProviderUnavailableException;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import com.olusegunlight.wallet.payment.service.PaymentReconciler;
import com.olusegunlight.wallet.payment.service.PaymentService;
import com.olusegunlight.wallet.support.MutableClock;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaymentReconciliationTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final Instant START = Instant.parse("2026-06-01T09:00:00Z");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PaymentReconciler reconciler;

    @Autowired
    PaymentService paymentService;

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
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void startTheClock() {
        clock.setTo(START);
    }

    @AfterEach
    void resetTheWorld() {
        clock.reset();
        provider.repair();
    }

    @Test
    void aPaymentNobodyVerifiedIsSettledAndCreditedByTheJob() {
        String email = customer();
        PaymentIntent payment = startPayment(email);
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        clock.setTo(START.plus(Duration.ofMinutes(20)));
        reconciler.reconcile();

        PaymentIntent settled = payments.findById(payment.getId()).orElseThrow();
        assertThat(settled.getStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(settled.isCredited()).isTrue();
        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    @Test
    void aFreshPaymentIsLeftAloneForTheWebhookToHandle() {
        PaymentIntent payment = startPayment(customer());
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        clock.setTo(START.plus(Duration.ofMinutes(5)));
        reconciler.reconcile();

        assertThat(statusOf(payment)).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void anExpiredPaymentThatWasActuallyPaidIsHonoured() {
        PaymentIntent payment = startPayment(customer());
        clock.setTo(START.plus(Duration.ofHours(1)));
        paymentService.expireOverdue();
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        reconciler.reconcile();

        assertThat(statusOf(payment)).isEqualTo(PaymentStatus.SUCCESSFUL);
    }

    @Test
    void aPaymentIsNotAskedAboutAgainUntilAnHourHasPassed() {
        PaymentIntent payment = startPayment(customer());
        clock.setTo(START.plus(Duration.ofMinutes(20)));
        reconciler.reconcile();
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        clock.setTo(START.plus(Duration.ofMinutes(30)));
        reconciler.reconcile();
        assertThat(statusOf(payment)).isEqualTo(PaymentStatus.PENDING);

        clock.setTo(START.plus(Duration.ofMinutes(81)));
        reconciler.reconcile();
        assertThat(statusOf(payment)).isEqualTo(PaymentStatus.SUCCESSFUL);
    }

    @Test
    void paymentsOlderThanADayAreNoLongerChased() {
        PaymentIntent payment = startPayment(customer());
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        clock.setTo(START.plus(Duration.ofHours(25)));
        reconciler.reconcile();

        assertThat(statusOf(payment)).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void aProviderOutageEndsTheRunQuietly() {
        startPayment(customer());
        provider.breakWith(new PaymentProviderUnavailableException("Flutterwave down"));
        clock.setTo(START.plus(Duration.ofMinutes(20)));

        assertThatCode(() -> reconciler.reconcile()).doesNotThrowAnyException();
    }

    @Test
    void opsCanReconcileAPaymentStraightAway() {
        PaymentIntent payment = startPayment(customer());
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        assertThat(reconcileAs(tokenFor(Role.OPS), payment.getId()))
                .hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("SUCCESSFUL");
        assertThat(payments.findById(payment.getId()).orElseThrow().isCredited()).isTrue();
    }

    @Test
    void customersCannotForceAReconciliation() {
        PaymentIntent payment = startPayment(customer());

        assertThat(reconcileAs(accessToken(customer()), payment.getId())).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void reconcilingAnUnknownPaymentIs404() {
        assertThat(reconcileAs(tokenFor(Role.OPS), UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MockMvcTester.MockMvcRequestBuilder reconcileAs(String token, UUID paymentId) {
        return mvc.post().uri("/api/v1/admin/payments/{id}/reconcile", paymentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String tokenFor(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Staff Member", role));
        return accessToken(email);
    }

    private PaymentIntent startPayment(String email) {
        String body = bodyOf(mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "5000.00"}
                        """)
                .exchange());
        return payments.findById(UUID.fromString(JsonPath.read(body, "$.id"))).orElseThrow();
    }

    private PaymentStatus statusOf(PaymentIntent payment) {
        return payments.findById(payment.getId()).orElseThrow().getStatus();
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
