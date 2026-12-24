package com.olusegunlight.wallet.payment.service;

import com.olusegunlight.wallet.outbox.service.OutboxHandler;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CreditPaymentHandler implements OutboxHandler {

    public static final String TYPE = "payment.credit";

    private final PaymentCheckout paymentCheckout;

    public CreditPaymentHandler(PaymentCheckout paymentCheckout) {
        this.paymentCheckout = paymentCheckout;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void handle(UUID paymentId) {
        paymentCheckout.creditIfDue(paymentId);
    }
}
