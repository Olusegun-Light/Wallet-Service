package com.olusegunlight.wallet.payment;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.provider.PaymentProviderUnavailableException;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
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
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaymentCheckoutTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PaymentIntentRepository payments;

    @Autowired
    FakePaymentProvider provider;

    @AfterEach
    void repairTheProvider() {
        provider.repair();
    }

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    UserAccountRepository users;

    @AfterEach
    void repairTheFakes() {
        provider.repair();
        ledger.repair();
    }

    @Test
    void startingAPaymentReturnsTheProvidersCheckoutLink() {
        assertThat(start(accessToken(customer()), "5000.00"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.checkoutUrl", v -> v.assertThat().asString().startsWith("https://checkout.test/pay/pay_"));
    }

    @Test
    void whenTheProviderIsDownTheCustomerGets503AndThePaymentWillSimplyExpire() {
        provider.breakWith(new PaymentProviderUnavailableException("Flutterwave down"));
        String token = accessToken(customer());

        assertThat(start(token, "5000.00"))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("PAYMENT_PROVIDER_UNAVAILABLE"));
    }

    @Test
    void aSuccessfulPaymentIsConfirmedWithTheProviderNotTrustedFromTheClient() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        assertThat(verify(token, payment.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("SUCCESSFUL"));
    }

    @Test
    void aSuccessForTheWrongAmountIsNotAccepted() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "successful", "100.00", "NGN");

        verify(token, payment.getId()).exchange();

        PaymentIntent stored = payments.findById(payment.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(stored.getFailureReason()).isEqualTo("AMOUNT_MISMATCH");
    }

    @Test
    void aDeclinedPaymentIsMarkedFailed() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "failed", "5000.00", "NGN");

        assertThat(verify(token, payment.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("FAILED"));
    }

    @Test
    void aPaymentTheProviderIsStillProcessingStaysPending() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));

        assertThat(verify(token, payment.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("PENDING"));
    }

    @Test
    void customersCannotVerifySomeoneElsesPayment() {
        PaymentIntent adaPayment = paymentFrom(start(accessToken(customer()), "5000.00"));

        assertThat(verify(accessToken(customer()), adaPayment.getId())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void verifyingAFinishedPaymentAgainIsHarmlessAndDoesNotAskTheProvider() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");
        verify(token, payment.getId()).exchange();
        provider.breakWith(new PaymentProviderUnavailableException("Flutterwave down"));

        assertThat(verify(token, payment.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("SUCCESSFUL"));
    }

    @Test
    void aCancelledPaymentIsStillCheckedBecauseTheMoneyMayHaveArrived() {
        String token = accessToken(customer());
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        cancel(token, payment.getId()).exchange();
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        assertThat(verify(token, payment.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("SUCCESSFUL"));
    }

    private MockMvcTester.MockMvcRequestBuilder cancel(String token, UUID paymentId) {
        return mvc.post().uri("/api/v1/payments/{id}/cancel", paymentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    @Test
    void aSuccessfulPaymentCreditsTheWalletExactlyOnce() {
        String email = customer();
        String token = accessToken(email);
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");

        verify(token, payment.getId()).exchange();
        verify(token, payment.getId()).exchange();

        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
        assertThat(payments.findById(payment.getId()).orElseThrow().isCredited()).isTrue();
    }

    @Test
    void aLedgerOutageWhileCreditingIsRecoveredByVerifyingAgain() {
        String email = customer();
        String token = accessToken(email);
        PaymentIntent payment = paymentFrom(start(token, "5000.00"));
        provider.willReport(payment.getReference(), "successful", "5000.00", "NGN");
        ledger.breakWith(new LedgerUnavailableException("ledger down"));

        assertThat(verify(token, payment.getId())).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
        PaymentIntent paidButNotCredited = payments.findById(payment.getId()).orElseThrow();
        assertThat(paidButNotCredited.getStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(paidButNotCredited.isCredited()).isFalse();

        ledger.repair();
        assertThat(verify(token, payment.getId())).hasStatusOk();

        assertThat(ledger.balance(walletOf(email))).isEqualByComparingTo("5000.00");
    }

    private String walletOf(String email) {
        return users.findByEmail(email).orElseThrow().getLedgerAccountId();
    }

    private PaymentIntent paymentFrom(MockMvcTester.MockMvcRequestBuilder request) {
        UUID id = UUID.fromString(JsonPath.read(bodyOf(request.exchange()), "$.id"));
        return payments.findById(id).orElseThrow();
    }

    private MockMvcTester.MockMvcRequestBuilder start(String token, String amount) {
        return mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "%s"}
                        """.formatted(amount));
    }

    private MockMvcTester.MockMvcRequestBuilder verify(String token, UUID paymentId) {
        return mvc.post().uri("/api/v1/payments/{id}/verify", paymentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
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
