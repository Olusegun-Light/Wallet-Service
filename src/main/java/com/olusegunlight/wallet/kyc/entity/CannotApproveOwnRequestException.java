package com.olusegunlight.wallet.kyc.entity;

public class CannotApproveOwnRequestException extends RuntimeException {

    public CannotApproveOwnRequestException() {
        super("You cannot decide on a request you made yourself");
    }
}
