package com.olusegunlight.wallet.ledger.client;

public class LedgerRejectedException extends RuntimeException {

    private final String code;

    public LedgerRejectedException(String code) {
        super("Ledger rejected the request: " + code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
