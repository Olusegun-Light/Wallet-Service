package com.olusegunlight.wallet.payment.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "wallet.payments.reconciliation")
public record ReconciliationProperties(@NotNull Duration every, @NotNull Duration grace, @NotNull Duration lookBack,
                                       @NotNull Duration recheckAfter, @Positive int batchSize) {
}
