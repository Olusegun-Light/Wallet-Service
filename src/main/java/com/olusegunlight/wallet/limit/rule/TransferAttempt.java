package com.olusegunlight.wallet.limit.rule;

import com.olusegunlight.wallet.user.entity.KycTier;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferAttempt(UUID senderId, KycTier tier, BigDecimal amount, Instant at) {
}
