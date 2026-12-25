package com.olusegunlight.wallet.notification;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.messaging.config.MessagingConfig;
import com.olusegunlight.wallet.messaging.service.EventPublishException;
import com.olusegunlight.wallet.messaging.service.EventPublisher;
import com.olusegunlight.wallet.notification.entity.Notification;
import com.olusegunlight.wallet.notification.repository.NotificationRepository;
import com.olusegunlight.wallet.outbox.job.OutboxRelay;
import com.olusegunlight.wallet.payment.FakePaymentProvider;
import com.olusegunlight.wallet.payment.messaging.PaymentCreditedMessage;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PaymentNotificationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OutboxRelay relay;

    @Autowired
    EventPublisher publisher;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    NotificationRepository notifications;

    @Autowired
    PaymentIntentRepository payments;

    @Autowired
    UserAccountRepository users;

    @Autowired
    FakePaymentProvider provider;

    @Test
    void aCreditedPaymentReachesTheCustomerAsANotification() {
        String email = customer();
        payAndConfirm(email);

        relay.relay();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<Notification> received = notifications.findByUserIdOrderByCreatedAtDesc(userIdOf(email));
            assertThat(received).hasSize(1);
            assertThat(received.getFirst().getText()).isEqualTo("NGN 5000.00 was added to your wallet");
        });
    }

    @Test
    void aMessageDeliveredTwiceIsRecordedOnce() {
        UUID userId = userIdOf(customer());
        PaymentCreditedMessage message = new PaymentCreditedMessage(UUID.randomUUID(), userId, "750.00");
        String messageId = "payment.credited:" + message.paymentId();

        publisher.publish(MessagingConfig.PAYMENT_CREDITED, messageId, message);
        publisher.publish(MessagingConfig.PAYMENT_CREDITED, messageId, message);

        await().atMost(Duration.ofSeconds(10)).during(Duration.ofSeconds(1))
                .until(() -> notifications.findByUserIdOrderByCreatedAtDesc(userId).size() == 1);
    }

    @Test
    void aMessageThatCanNeverSucceedEndsUpInTheDeadLetterQueue() {
        PaymentCreditedMessage message = new PaymentCreditedMessage(UUID.randomUUID(), UUID.randomUUID(), "100.00");
        String messageId = "payment.credited:" + message.paymentId();

        publisher.publish(MessagingConfig.PAYMENT_CREDITED, messageId, message);

        Message dead = rabbit.receive(MessagingConfig.NOTIFICATIONS_DLQ, 10_000);
        assertThat(dead).isNotNull();
        assertThat(dead.getMessageProperties().getMessageId()).isEqualTo(messageId);
    }

    @Test
    void publishingToARoutingKeyNobodyListensToFails() {
        assertThatThrownBy(() -> publisher.publish("nobody.listens", "test:" + UUID.randomUUID(), "hello"))
                .isInstanceOf(EventPublishException.class)
                .hasMessageContaining("No queue is bound");
    }

    @Test
    void customersSeeOnlyTheirOwnNotificationsNewestFirst() {
        String ada = customer();
        String bola = customer();
        UUID adaId = userIdOf(ada);
        publisher.publish(MessagingConfig.PAYMENT_CREDITED, "payment.credited:" + UUID.randomUUID(),
                new PaymentCreditedMessage(UUID.randomUUID(), adaId, "100.00"));
        await().atMost(Duration.ofSeconds(10))
                .until(() -> notifications.findByUserIdOrderByCreatedAtDesc(adaId).size() == 1);
        publisher.publish(MessagingConfig.PAYMENT_CREDITED, "payment.credited:" + UUID.randomUUID(),
                new PaymentCreditedMessage(UUID.randomUUID(), adaId, "200.00"));
        await().atMost(Duration.ofSeconds(10))
                .until(() -> notifications.findByUserIdOrderByCreatedAtDesc(adaId).size() == 2);

        assertThat(mvc.get().uri("/api/v1/me/notifications")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(ada)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", length -> assertThat(length)
                        .isEqualTo(2))
                .hasPathSatisfying("$[0].text", text -> assertThat(text)
                        .isEqualTo("NGN 200.00 was added to your wallet"));
        assertThat(mvc.get().uri("/api/v1/me/notifications")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(bola)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", length -> assertThat(length).isEqualTo(0));
    }

    @Test
    void notificationsNeedALogin() {
        assertThat(mvc.get().uri("/api/v1/me/notifications")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private void payAndConfirm(String email) {
        String body = bodyOf(mvc.post().uri("/api/v1/payments")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(email))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"amount": "5000.00"}
                        """)
                .exchange());
        String reference = payments.findById(UUID.fromString(JsonPath.read(body, "$.id"))).orElseThrow().getReference();
        provider.willReport(reference, "successful", "5000.00", "NGN");
        mvc.post().uri("/api/v1/webhooks/flutterwave")
                .header("verif-hash", "test-webhook-hash")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"event": "charge.completed", "data": {"tx_ref": "%s", "status": "successful"}}
                        """.formatted(reference))
                .exchange();
    }

    private UUID userIdOf(String email) {
        return users.findByEmail(email).orElseThrow().getId();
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
