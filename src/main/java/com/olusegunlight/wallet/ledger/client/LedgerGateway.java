package com.olusegunlight.wallet.ledger.client;

public interface LedgerGateway {

    LedgerAccount openWallet(String handle, String name);

    LedgerBalance balanceOf(String accountId);
}
