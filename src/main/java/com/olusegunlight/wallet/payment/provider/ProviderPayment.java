package com.olusegunlight.wallet.payment.provider;

import java.math.BigDecimal;

public record ProviderPayment(String reference, String status, BigDecimal amount, String currency) {

    public boolean isSuccessful() {
        return "successful".equals(status);
    }

    public boolean isFailed() {
        return "failed".equals(status);
    }
}
