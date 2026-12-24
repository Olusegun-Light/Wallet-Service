package com.olusegunlight.wallet.outbox.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "wallet.outbox")
public record OutboxProperties(@NotNull Duration pollInterval, @Positive int batchSize,
                               @Positive int maxAttempts,
                               @NotNull Duration retryDelay, @NotNull Duration lease) {
}
