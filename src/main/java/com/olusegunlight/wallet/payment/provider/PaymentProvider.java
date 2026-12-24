package com.olusegunlight.wallet.payment.provider;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentProvider {

    String createCheckout(String reference, BigDecimal amount, String customerEmail, String customerName);

    ProviderPayment findByReference(String reference);

    List<Bank> listBanks(String country);
}
