package com.olusegunlight.wallet.user.service;

public class GoogleSignInException extends RuntimeException {

    private final String reason;

    public GoogleSignInException(String reason) {
        super("Google sign-in refused: " + reason);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
