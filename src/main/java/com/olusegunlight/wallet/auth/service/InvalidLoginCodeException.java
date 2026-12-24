package com.olusegunlight.wallet.auth.service;

public class InvalidLoginCodeException extends RuntimeException {

    public InvalidLoginCodeException() {
        super("This sign-in code is invalid, expired or already used.");
    }
}
