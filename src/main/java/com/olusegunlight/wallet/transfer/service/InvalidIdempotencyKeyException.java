package com.olusegunlight.wallet.transfer.service;

public class InvalidIdempotencyKeyException extends RuntimeException {

    public InvalidIdempotencyKeyException() {
        super("Idempotency-Key must be 1-100 characters");
    }
}
