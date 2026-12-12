package com.olusegunlight.wallet.balance.service;

import com.olusegunlight.wallet.ledger.client.LedgerBalance;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.springframework.stereotype.Service;

@Service
public class BalanceService {

    private final UserAccountRepository users;
    private final LedgerGateway ledger;

    public BalanceService(UserAccountRepository users, LedgerGateway ledger) {
        this.users = users;
        this.ledger = ledger;
    }

    public LedgerBalance balanceOf(String email) {
        UserAccount user = users.findByEmail(email).orElseThrow(WalletNotFoundException::new);
        if (user.getLedgerAccountId() == null) {
            throw new WalletNotFoundException();
        }
        return ledger.balanceOf(user.getLedgerAccountId());
    }
}
