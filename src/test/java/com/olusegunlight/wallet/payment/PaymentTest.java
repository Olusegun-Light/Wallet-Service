package com.olusegunlight.wallet.payment;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.config.SchedulingConfig;
import com.olusegunlight.wallet.payment.entity.IllegalPaymentTransitionException;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.job.PaymentExpiryJob;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import com.olusegunlight.wallet.payment.service.PaymentService;
import com.olusegunlight.wallet.support.MutableClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaymentTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final Instant NOON = Instant.parse("2026-12-15T11:00:00Z");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PaymentService paymentService;

    @Autowired
    PaymentIntentRepository payments;

    @Autowired
    MutableClock clock;

    @Autowired
    PaymentExpiryJob expiryJob;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    ApplicationContext context;

    @BeforeEach
    void startAtNoon() {
        clock.setTo(NOON);
    }

    @AfterEach
    void resetTheClock() {
        clock.reset();
        redis.delete("lock:payment-expiry");
    }

    @Test
    void theExpiryJobIsSwitchedOffInTests() {
        assertThat(context.getBeanNamesForType(SchedulingConfig.class)).isEmpty();
    }

    @Test
    void startingAPaymentCreatesAPendingIntentThatExpiresIn30Minutes() {
        assertThat(start(accessToken(customer()), "5000.00"))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("PENDING"))
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("5000.00"))
                .hasPathSatisfying("$.reference", v -> v.assertThat().asString().startsWith("pay_"))
                .hasPathSatisfying("$.expiresAt", v -> v.assertThat().isEqualTo("2026-12-15T11:30:00Z"));
    }

    @Test
    void amountsBelowTheMinimumAreRejected() {
        assertThat(start(accessToken(customer()), "99.99")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void customersCannotSeeOtherCustomersPayments() {
        UUID adaPayment = paymentIdOf(start(accessToken(customer()), "5000.00"));

        assertThat(mvc.get().uri("/api/v1/payments/{id}", adaPayment)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(customer())))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("PAYMENT_NOT_FOUND"));
    }

    @Test
    void overduePaymentsExpire() {
        String token = accessToken(customer());
        UUID paymentId = paymentIdOf(start(token, "5000.00"));

        clock.setTo(NOON.plus(Duration.ofMinutes(29)));
        paymentService.expireOverdue();
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.PENDING);

        clock.setTo(NOON.plus(Duration.ofMinutes(30)));
        paymentService.expireOverdue();
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.EXPIRED);
    }

    @Test
    void theExpiryJobSkipsItsRunWhileAnotherInstanceHoldsTheLock() {
        UUID paymentId = paymentIdOf(start(accessToken(customer()), "5000.00"));
        clock.setTo(NOON.plus(Duration.ofHours(1)));
        redis.opsForValue().set("lock:payment-expiry", "another-instance", Duration.ofMinutes(1));

        expiryJob.expireOverduePayments();
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.PENDING);

        redis.delete("lock:payment-expiry");
        expiryJob.expireOverduePayments();
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.EXPIRED);
    }

    @Test
    void aLateSuccessAfterExpiryIsStillHonoured() {
        UUID paymentId = paymentIdOf(start(accessToken(customer()), "5000.00"));
        clock.setTo(NOON.plus(Duration.ofHours(1)));
        paymentService.expireOverdue();

        paymentService.markSuccessful(paymentId);

        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.SUCCESSFUL);
    }

    @Test
    void aFailedPaymentCanNeverSucceed() {
        UUID paymentId = paymentIdOf(start(accessToken(customer()), "5000.00"));
        paymentService.markFailed(paymentId, "Card declined");

        assertThatThrownBy(() -> paymentService.markSuccessful(paymentId))
                .isInstanceOf(IllegalPaymentTransitionException.class);
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void theExpiryJobBumpsTheVersionSoAStaleWriteIsRejected() {
        UUID paymentId = paymentIdOf(start(accessToken(customer()), "5000.00"));
        PaymentIntent staleCopy = payments.findById(paymentId).orElseThrow();

        clock.setTo(NOON.plus(Duration.ofHours(1)));
        paymentService.expireOverdue();

        staleCopy.fail("Card declined", Instant.now(clock));
        assertThatThrownBy(() -> payments.save(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.EXPIRED);
    }

    @Test
    void aCustomerCanCancelTheirPendingPayment() {
        String token = accessToken(customer());
        UUID paymentId = paymentIdOf(start(token, "5000.00"));

        assertThat(cancel(token, paymentId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> v.assertThat().isEqualTo("CANCELLED"));
        assertThat(cancel(token, paymentId))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("ILLEGAL_PAYMENT_TRANSITION"));
    }

    @Test
    void customersCannotCancelSomeoneElsesPayment() {
        UUID adaPayment = paymentIdOf(start(accessToken(customer()), "5000.00"));

        assertThat(cancel(accessToken(customer()), adaPayment)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(statusOf(adaPayment)).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void moneyThatArrivesAfterACancelIsStillHonoured() {
        String token = accessToken(customer());
        UUID paymentId = paymentIdOf(start(token, "5000.00"));
        cancel(token, paymentId).exchange();

        paymentService.markSuccessful(paymentId);

        assertThat(statusOf(paymentId)).isEqualTo(PaymentStatus.SUCCESSFUL);
    }

    private MockMvcTester.MockMvcRequestBuilder cancel(String token, UUID paymentId) {
        return mvc.post().uri("/api/v1/payments/{id}/cancel", paymentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockMvcTester.MockMvcRequestBuilder start(String token, String amount) {
        return mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "%s"}
                        """.formatted(amount));
    }

    private PaymentStatus statusOf(UUID paymentId) {
        return payments.findById(paymentId).orElseThrow().getStatus();
    }

    private UUID paymentIdOf(MockMvcTester.MockMvcRequestBuilder request) {
        return UUID.fromString(JsonPath.read(bodyOf(request.exchange()), "$.id"));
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
