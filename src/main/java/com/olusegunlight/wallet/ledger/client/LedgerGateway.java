package com.olusegunlight.wallet.ledger.client;

import java.math.BigDecimal;

public interface LedgerGateway {

    LedgerAccount openWallet(String handle, String name);

    LedgerBalance balanceOf(String accountId);

    LedgerTransfer transfer(String fromAccountId, String toAccountId, BigDecimal amount, String idempotencyKey);
}
