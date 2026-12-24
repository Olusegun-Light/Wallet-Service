package com.olusegunlight.wallet.transfer.service;

public class TooManyTransfersException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyTransfersException(long retryAfterSeconds) {
        super("You are sending money too quickly. Try again in " + retryAfterSeconds + " seconds.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
