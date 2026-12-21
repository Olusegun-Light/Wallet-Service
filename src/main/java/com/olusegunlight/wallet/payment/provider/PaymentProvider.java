package com.olusegunlight.wallet.payment.provider;

import java.math.BigDecimal;
import java.security.Provider;

public interface PaymentProvider {

    String createCheckout(String reference, BigDecimal amount, String customerEmail, String customerName);

    ProviderPayment findByReference(String reference);
}
