package com.olusegunlight.wallet.transfer.service;

public class CannotSendToSelfException extends RuntimeException {

    public CannotSendToSelfException() {
        super("You cannot send money to yourself");
    }
}
