package com.olusegunlight.wallet.notification.dto;

import com.olusegunlight.wallet.notification.entity.Notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(UUID id, String text, Instant createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getText(), notification.getCreatedAt());
    }
}
