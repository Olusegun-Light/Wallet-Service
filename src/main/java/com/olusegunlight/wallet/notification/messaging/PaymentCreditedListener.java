package com.olusegunlight.wallet.notification.messaging;

import com.olusegunlight.wallet.messaging.config.MessagingConfig;
import com.olusegunlight.wallet.notification.service.NotificationService;
import com.olusegunlight.wallet.payment.messaging.PaymentCreditedMessage;
import com.olusegunlight.wallet.user.service.UserNotFoundException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class PaymentCreditedListener {

    private final NotificationService notificationService;

    public PaymentCreditedListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = MessagingConfig.NOTIFICATIONS_QUEUE)
    public void onPaymentCredited(PaymentCreditedMessage message,
                                 @Header(AmqpHeaders.MESSAGE_ID) String messageId) {
        try {
            notificationService.recordPaymentCredited(messageId, message);
        } catch (UserNotFoundException ex) {
            throw new AmqpRejectAndDontRequeueException("Unknown user " + message.userId(), ex);
        }
    }
}
