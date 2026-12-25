package com.olusegunlight.wallet.payment.dto;

import com.olusegunlight.wallet.payment.entity.PaymentIntent;

import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID id, String reference, String amount, String status,
                              String checkoutUrl, Instant expiresAt) {

    public static PaymentResponse from(PaymentIntent payment) {
        return new PaymentResponse(payment.getId(), payment.getReference(), payment.getAmount().toPlainString(),
                payment.getStatus().name(), payment.getCheckoutUrl(), payment.getExpiresAt());
    }
}
