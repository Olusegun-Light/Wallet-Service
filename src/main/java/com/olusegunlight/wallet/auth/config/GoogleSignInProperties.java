package com.olusegunlight.wallet.auth.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;

@Validated
@ConfigurationProperties(prefix = "wallet.google")
public record GoogleSignInProperties(@NotNull URI successRedirect, @NotNull URI failureRedirect) {
}
