package com.olusegunlight.wallet.notification.controller;

import com.olusegunlight.wallet.notification.dto.NotificationResponse;
import com.olusegunlight.wallet.notification.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/me/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> myNotifications(Authentication authentication) {
        return notificationService.findMine(authentication.getName()).stream()
                .map(NotificationResponse::from)
                .toList();
    }
}
