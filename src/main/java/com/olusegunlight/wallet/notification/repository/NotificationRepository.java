package com.olusegunlight.wallet.notification.repository;

import com.olusegunlight.wallet.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByMessageId(String messageId);

    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
