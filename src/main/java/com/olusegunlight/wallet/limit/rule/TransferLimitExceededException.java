package com.olusegunlight.wallet.limit.rule;

import java.math.BigDecimal;

public class TransferLimitExceededException extends RuntimeException {

    private final String code;
    private final BigDecimal limit;

    public TransferLimitExceededException(String code, String message, BigDecimal limit) {
        super(message);
        this.code = code;
        this.limit = limit;
    }

    public String getCode() {
        return code;
    }

    public BigDecimal getLimit() {
        return limit;
    }
}
