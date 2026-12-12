package com.olusegunlight.wallet.ledger.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;

@Validated
@ConfigurationProperties(prefix = "wallet.ledger")
public record LedgerProperties(@NotNull URI baseUrl) {
}
