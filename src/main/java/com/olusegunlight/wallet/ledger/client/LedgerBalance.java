package com.olusegunlight.wallet.ledger.client;

import java.math.BigDecimal;

public record LedgerBalance(String accountId, BigDecimal amount, String currency) {
}
