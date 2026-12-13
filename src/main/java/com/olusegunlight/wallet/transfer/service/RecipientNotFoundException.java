package com.olusegunlight.wallet.transfer.service;

public class RecipientNotFoundException extends RuntimeException {

    public RecipientNotFoundException() {
        super("No wallet found for that recipient");
    }
}
