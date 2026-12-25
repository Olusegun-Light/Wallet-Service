package com.olusegunlight.wallet.payment.provider;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;

@Validated
@ConfigurationProperties(prefix = "wallet.flutterwave")
public record FlutterwaveProperties(@NotNull URI baseUrl, @NotBlank String secretKey,
                                    @NotBlank String webhookHash, @NotNull URI redirectUrl) {

    @Override
    public String toString() {
        return "FlutterwaveProperties[baseUrl=" + baseUrl + ", secretKey=****," +
                "webhookHash=****, redirectUrl=" + redirectUrl
                + "]";
    }
}
