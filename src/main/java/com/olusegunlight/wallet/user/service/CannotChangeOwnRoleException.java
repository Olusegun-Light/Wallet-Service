package com.olusegunlight.wallet.user.service;

public class CannotChangeOwnRoleException extends RuntimeException {

    public CannotChangeOwnRoleException() {
        super("You cannot change your own role");
    }
}
