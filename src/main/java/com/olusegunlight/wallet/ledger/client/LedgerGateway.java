package com.olusegunlight.wallet.ledger.client;

import java.math.BigDecimal;

public interface LedgerGateway {

    LedgerAccount openWallet(String handle, String name);

    LedgerBalance balanceOf(String accountId);

    void deposit(String accountId, BigDecimal amount, String idempotencyKey);

    LedgerTransfer transfer(String fromAccountId, String toAccountId, BigDecimal amount, String idempotencyKey);
}
