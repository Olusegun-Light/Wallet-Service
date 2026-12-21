package com.olusegunlight.wallet.payment.provider;

public class PaymentProviderUnavailableException extends RuntimeException {

    public PaymentProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public PaymentProviderUnavailableException(String message) {
        super(message);
    }
}
