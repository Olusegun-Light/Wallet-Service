package com.olusegunlight.wallet.user.service;

import com.olusegunlight.wallet.ledger.client.LedgerAccount;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    private final UserService userService;
    private final LedgerGateway ledger;
    private final UserAccountRepository users;

    public RegistrationService(UserService userService, LedgerGateway ledger, UserAccountRepository users) {
        this.userService = userService;
        this.ledger = ledger;
        this.users = users;
    }

    public UserAccount register(RegisterRequest request) {
        UserAccount user = userService.register(request);
        try {
            return openWallet(user);
        } catch (LedgerUnavailableException ex) {
            log.warn("Registered user {} without a ledger wallet: {}", user.getId(), ex.getMessage());
            return user;
        }
    }

    public void ensureWallet(String email) {
        UserAccount user = userService.findByEmail(email);
        if (user.getLedgerAccountId() == null) {
            openWallet(user);
        }
    }

    public void ensureWalletFor(UUID userId) {
        UserAccount user = userService.findById(userId);
        if (user.getLedgerAccountId() == null) {
            openWallet(user);
        }
    }

    public int openMissingWallets() {
        List<UserAccount> waiting = users.findTop50ByRoleAndLedgerAccountIdIsNullOrderByCreatedAtAsc(Role.CUSTOMER);
        int opened = 0;
        for (UserAccount user : waiting) {
            try {
                openWallet(user);
                opened++;
            } catch (LedgerUnavailableException ex) {
                log.warn("Ledger still unavailable; {} customers still waiting for a wallet", waiting.size() - opened);
                break;
            }
        }
        return opened;
    }

    private UserAccount openWallet(UserAccount user) {
        LedgerAccount wallet = ledger.openWallet(user.ledgerHandle(), user.getFullName());
        return userService.attachLedgerAccount(user.getId(), wallet.id());
    }
}
