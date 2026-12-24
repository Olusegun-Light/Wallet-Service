package com.olusegunlight.wallet.user.service;

import com.olusegunlight.wallet.outbox.service.OutboxHandler;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class OpenWalletHandler implements OutboxHandler {

    public static final String TYPE = "user.open-wallet";

    private final RegistrationService registrationService;

    public OpenWalletHandler(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void handle(UUID userId) {
        registrationService.ensureWalletFor(userId);
    }
}
