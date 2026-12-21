package com.olusegunlight.wallet.payment;

import com.olusegunlight.wallet.payment.provider.PaymentProvider;
import com.olusegunlight.wallet.payment.provider.ProviderPayment;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class FakePaymentProvider implements PaymentProvider {

    private final Map<String, ProviderPayment> outcomes = new ConcurrentHashMap<>();
    private volatile RuntimeException failure;

    @Override
    public String createCheckout(String reference, BigDecimal amount, String customerEmail, String customerName) {
        failIfBroken();
        return "https://checkout.test/pay/" + reference;
    }

    @Override
    public ProviderPayment findByReference(String reference) {
        failIfBroken();
        return outcomes.getOrDefault(reference, new ProviderPayment(reference, "pending", null, null));
    }

    public void willReport(String reference, String status, String amount, String currency) {
        outcomes.put(reference, new ProviderPayment(reference, status, new BigDecimal(amount), currency));
    }

    public void breakWith(RuntimeException failure) {
        this.failure = failure;
    }

    public void repair() {
        this.failure = null;
    }

    private void failIfBroken() {
        RuntimeException current = failure;
        if (current != null) {
            throw current;
        }
    }
}
