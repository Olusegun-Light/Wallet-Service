package com.olusegunlight.wallet.ledger;

import com.olusegunlight.wallet.ledger.client.LedgerAccount;
import com.olusegunlight.wallet.ledger.client.LedgerBalance;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryLedgerGateway implements LedgerGateway {

    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();
    private volatile RuntimeException failure;

    @Override
    public LedgerAccount openWallet(String handle, String name) {
        failIfBroken();
        String id = "wallet:" + handle;
        balances.putIfAbsent(id, BigDecimal.ZERO.setScale(2));
        return new LedgerAccount(id, name, "LIABILITY", "NGN");
    }

    @Override
    public LedgerBalance balanceOf(String accountId) {
        failIfBroken();
        BigDecimal amount = balances.get(accountId);
        if (amount == null) {
            throw new IllegalStateException("No ledger account " + accountId);
        }
        return new LedgerBalance(accountId, amount, "NGN");
    }

    public void deposit(String accountId, String amount) {
        balances.merge(accountId, new BigDecimal(amount), BigDecimal::add);
    }

    public boolean hasAccount(String accountId) {
        return balances.containsKey(accountId);
    }

    public void breakWith(RuntimeException failure) {
        this.failure = failure;
    }

    public void repair() {
        this.failure = null;
    }

    private void failIfBroken() {
        RuntimeException current = failure;
        if (current != null) {
            throw current;
        }
    }
}
