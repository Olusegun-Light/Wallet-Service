package com.olusegunlight.wallet.kyc.service;

import java.util.UUID;

public class TierRequestNotFoundException extends RuntimeException {

    public TierRequestNotFoundException(UUID id) {
        super("No tier change request with id " + id);
    }
}
