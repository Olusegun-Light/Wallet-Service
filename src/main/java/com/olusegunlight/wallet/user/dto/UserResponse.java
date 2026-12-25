package com.olusegunlight.wallet.user.dto;

import com.olusegunlight.wallet.user.entity.UserAccount;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String email, String fullName, String role, Instant createdAt) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getRole().name(), user.getCreatedAt());
    }
}
