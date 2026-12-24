package com.olusegunlight.wallet.payment;

import com.olusegunlight.wallet.payment.provider.Bank;
import com.olusegunlight.wallet.payment.provider.PaymentProvider;
import com.olusegunlight.wallet.payment.provider.ProviderPayment;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class FakePaymentProvider implements PaymentProvider {

    private final Map<String, ProviderPayment> outcomes = new ConcurrentHashMap<>();
    private final AtomicInteger bankListCalls = new AtomicInteger();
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

    @Override
    public List<Bank> listBanks(String country) {
        bankListCalls.incrementAndGet();
        failIfBroken();
        return List.of(new Bank("044", "Access Bank"), new Bank("058", "Guaranty Trust Bank"));
    }

    public int bankListCalls() {
        return bankListCalls.get();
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
