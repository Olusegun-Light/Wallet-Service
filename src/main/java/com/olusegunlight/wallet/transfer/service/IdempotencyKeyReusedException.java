package com.olusegunlight.wallet.transfer.service;

public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException() {
        super("This Idempotency-Key was already used for a different transfer");
    }
}
