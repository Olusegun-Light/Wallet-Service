package com.olusegunlight.wallet.balance.service;

public class WalletNotFoundException extends RuntimeException {

    public WalletNotFoundException() {
        super("You don't have a wallet yet");
    }
}
