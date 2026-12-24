package com.olusegunlight.wallet.transfer.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "wallet.transfers")
public record TransferRateProperties(@Positive int maxPerWindow, @NotNull Duration window) {
}
