package com.olusegunlight.wallet.kyc.entity;

public class RequestAlreadyDecidedException extends RuntimeException {

    public RequestAlreadyDecidedException(RequestStatus status) {
        super("This request was already " + status.name().toLowerCase());
    }
}
