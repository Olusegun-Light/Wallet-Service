package com.olusegunlight.wallet.user.service;

import com.olusegunlight.wallet.ledger.client.LedgerAccount;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.UserAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    private final UserService userService;
    private final LedgerGateway ledger;

    public RegistrationService(UserService userService, LedgerGateway ledger) {
        this.userService = userService;
        this.ledger = ledger;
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

    private UserAccount openWallet(UserAccount user) {
        LedgerAccount wallet = ledger.openWallet(user.ledgerHandle(), user.getFullName());
        return userService.attachLedgerAccount(user.getId(), wallet.id());
    }
}
