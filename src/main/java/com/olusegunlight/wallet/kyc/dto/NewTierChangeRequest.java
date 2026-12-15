package com.olusegunlight.wallet.kyc.dto;

import com.olusegunlight.wallet.user.entity.KycTier;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record NewTierChangeRequest(@NotNull UUID userId, @NotNull KycTier tier) {
}
