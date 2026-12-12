package com.olusegunlight.wallet.balance.dto;

import com.olusegunlight.wallet.ledger.client.LedgerBalance;

public record BalanceResponse(String amount, String currency) {

    public static BalanceResponse from(LedgerBalance balance) {
        return new BalanceResponse(balance.amount().toPlainString(), balance.currency());
    }
}
