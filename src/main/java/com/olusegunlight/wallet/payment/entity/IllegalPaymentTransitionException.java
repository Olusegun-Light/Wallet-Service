package com.olusegunlight.wallet.payment.entity;

public class IllegalPaymentTransitionException extends RuntimeException {

    public IllegalPaymentTransitionException(PaymentStatus from, PaymentStatus to) {
        super("A " + from.name().toLowerCase() + " payment cannot become " + to.name().toLowerCase());
    }
}
