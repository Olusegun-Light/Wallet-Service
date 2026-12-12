package com.olusegunlight.wallet.balance.service;

import com.olusegunlight.wallet.common.security.Requester;
import com.olusegunlight.wallet.ledger.client.LedgerBalance;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.UserService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class BalanceService {

    private final UserAccountRepository users;
    private final UserService userService;
    private final LedgerGateway ledger;

    public BalanceService(UserAccountRepository users, LedgerGateway ledger,  UserService userService) {
        this.users = users;
        this.ledger = ledger;
        this.userService = userService;
    }

    public LedgerBalance balanceOf(String email) {
        UserAccount user = users.findByEmail(email).orElseThrow(WalletNotFoundException::new);
        if (user.getLedgerAccountId() == null) {
            throw new WalletNotFoundException();
        }
        return ledger.balanceOf(user.getLedgerAccountId());
    }

    public LedgerBalance balanceOfUser(UUID userId, Requester requester) {
        return balanceOf(userService.findVisibleTo(userId, requester));
    }

    private LedgerBalance balanceOf(UserAccount user) {
        if(user.getLedgerAccountId() == null) {
            throw new WalletNotFoundException();
        }

        return ledger.balanceOf(user.getLedgerAccountId());
    }
}
