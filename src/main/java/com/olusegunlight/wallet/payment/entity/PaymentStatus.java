package com.olusegunlight.wallet.payment.entity;

import java.util.Set;

public enum PaymentStatus {
    PENDING,
    SUCCESSFUL,
    FAILED,
    EXPIRED;

    public boolean canMoveTo(PaymentStatus next) {
        return switch (this) {
            case PENDING -> Set.of(SUCCESSFUL, FAILED, EXPIRED).contains(next);
            case EXPIRED -> next == SUCCESSFUL;
            case SUCCESSFUL, FAILED -> false;
        };
    }

}
