package com.olusegunlight.wallet.payment.entity;

import java.util.Set;

public enum PaymentStatus {
    PENDING,
    SUCCESSFUL,
    FAILED,
    EXPIRED,
    CANCELLED;

    public boolean canMoveTo(PaymentStatus next) {
        return switch (this) {
            case PENDING -> Set.of(SUCCESSFUL, FAILED, EXPIRED, CANCELLED).contains(next);
            case EXPIRED, CANCELLED -> next == SUCCESSFUL;
            case SUCCESSFUL, FAILED -> false;
        };
    }

}
