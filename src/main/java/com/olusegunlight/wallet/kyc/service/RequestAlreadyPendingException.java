package com.olusegunlight.wallet.kyc.service;

public class RequestAlreadyPendingException extends RuntimeException {

    public RequestAlreadyPendingException() {
        super("This user already has a pending tier change request");
    }
}
