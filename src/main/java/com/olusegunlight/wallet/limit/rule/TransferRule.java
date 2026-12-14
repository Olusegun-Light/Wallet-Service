package com.olusegunlight.wallet.limit.rule;

public interface TransferRule {

    void check(TransferAttempt attempt);
}
