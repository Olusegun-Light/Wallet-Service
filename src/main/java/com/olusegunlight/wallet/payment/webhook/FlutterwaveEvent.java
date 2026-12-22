package com.olusegunlight.wallet.payment.webhook;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FlutterwaveEvent(String event, Data data) {

    public boolean isChargeCompleted() {
        return "charge.completed".equals(event) && data != null && data.txRef() != null;
    }

    public record Data(@JsonProperty("tx_ref") String txRef, String status) {
    }
}
