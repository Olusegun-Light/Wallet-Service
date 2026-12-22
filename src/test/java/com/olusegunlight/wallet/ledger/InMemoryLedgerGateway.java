package com.olusegunlight.wallet.ledger;

import com.olusegunlight.wallet.ledger.client.LedgerAccount;
import com.olusegunlight.wallet.ledger.client.LedgerBalance;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerRejectedException;
import com.olusegunlight.wallet.ledger.client.LedgerTransfer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryLedgerGateway implements LedgerGateway {

    private static final BigDecimal FEE = new BigDecimal("25.00");

    private volatile Duration latency = Duration.ZERO;

    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();
    private final Map<String, LedgerTransfer> transfersByKey = new ConcurrentHashMap<>();
    private final Set<String> depositKeys = ConcurrentHashMap.newKeySet();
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

    @Override
    public void deposit(String accountId, BigDecimal amount, String idempotencyKey) {
        failIfBroken();
        if (depositKeys.add(idempotencyKey)) {
            balances.merge(accountId, amount, BigDecimal::add);
        }
    }

    @Override
    public LedgerTransfer transfer(String fromAccountId, String toAccountId, BigDecimal amount,
                                   String idempotencyKey) {
        pauseForLatency();
        return transferNow(fromAccountId, toAccountId, amount, idempotencyKey);
    }

    private synchronized LedgerTransfer transferNow(String fromAccountId, String toAccountId, BigDecimal amount,
                                                    String idempotencyKey) {
        failIfBroken();
        LedgerTransfer earlier = transfersByKey.get(idempotencyKey);
        if (earlier != null) {
            return earlier;
        }
        BigDecimal debit = amount.add(FEE);
        if (balances.get(fromAccountId).compareTo(debit) < 0) {
            throw new LedgerRejectedException("INSUFFICIENT_FUNDS");
        }
        balances.merge(fromAccountId, debit.negate(), BigDecimal::add);
        balances.merge(toAccountId, amount, BigDecimal::add);
        LedgerTransfer entry = new LedgerTransfer("entry-" + UUID.randomUUID());
        transfersByKey.put(idempotencyKey, entry);
        return entry;
    }

    public BigDecimal balance(String accountId) {
        return balances.get(accountId);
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
        this.latency = Duration.ZERO;
    }

    public void slowDownBy(Duration latency) {
        this.latency = latency;
    }

    private void pauseForLatency() {
        try {
            Thread.sleep(latency);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void failIfBroken() {
        RuntimeException current = failure;
        if (current != null) {
            throw current;
        }
    }
}
