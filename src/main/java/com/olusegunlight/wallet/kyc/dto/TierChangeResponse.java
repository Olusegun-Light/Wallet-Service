package com.olusegunlight.wallet.kyc.dto;

import com.olusegunlight.wallet.kyc.entity.TierChangeRequest;

import java.util.UUID;

public record TierChangeResponse(UUID id, UUID userId, String requestedTier, String status,
                                 String requestedBy, String decidedBy) {

    public static TierChangeResponse from(TierChangeRequest request) {
        return new TierChangeResponse(request.getId(), request.getUserId(), request.getRequestedTier().name(),
                request.getStatus().name(), request.getRequestedBy(), request.getDecidedBy());
    }
}
