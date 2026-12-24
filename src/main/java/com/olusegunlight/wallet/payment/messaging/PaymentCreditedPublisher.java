package com.olusegunlight.wallet.payment.messaging;

import com.olusegunlight.wallet.messaging.config.MessagingConfig;
import com.olusegunlight.wallet.messaging.service.EventPublisher;
import com.olusegunlight.wallet.outbox.service.OutboxHandler;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.service.PaymentService;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentCreditedPublisher implements OutboxHandler {

    public static final String TYPE = "payment.publish-credited";

    private final PaymentService paymentService;
    private final EventPublisher publisher;

    public PaymentCreditedPublisher(PaymentService paymentService, EventPublisher publisher) {
        this.paymentService = paymentService;
        this.publisher = publisher;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void handle(UUID paymentId) {
        PaymentIntent payment = paymentService.findById(paymentId);
        PaymentCreditedMessage message = new PaymentCreditedMessage(payment.getId(), payment.getUserId(),
                payment.getAmount().toPlainString());
        publisher.publish(MessagingConfig.PAYMENT_CREDITED, "payment.credited:" + payment.getId(), message);
    }
}
