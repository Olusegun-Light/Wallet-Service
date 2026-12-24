package com.olusegunlight.wallet.auth.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "wallet.login-throttle")
public record LoginThrottleProperties(@Positive int maxFailures, @NotNull Duration window) {
}
