package com.olusegunlight.wallet.payment.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "wallet.payments")
public record PaymentProperties(@NotNull Duration ttl, @NotNull Duration expiryCheck) {
}
