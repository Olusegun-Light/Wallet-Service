package com.olusegunlight.wallet.notification.service;

import com.olusegunlight.wallet.notification.entity.Notification;
import com.olusegunlight.wallet.notification.repository.NotificationRepository;
import com.olusegunlight.wallet.payment.messaging.PaymentCreditedMessage;
import com.olusegunlight.wallet.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final UserService userService;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserService userService, Clock clock) {
        this.notifications = notifications;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Notification> findMine(String email) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userService.findByEmail(email).getId());
    }

    @Transactional
    public void recordPaymentCredited(String messageId, PaymentCreditedMessage message) {
        if (notifications.existsByMessageId(messageId)) {
            log.info("Ignoring duplicate message {}", messageId);
            return;
        }
        userService.findById(message.userId());
        String text = "NGN " + message.amount() + " was added to your wallet";
        notifications.save(new Notification(message.userId(), messageId, text, Instant.now(clock)));
    }
}
