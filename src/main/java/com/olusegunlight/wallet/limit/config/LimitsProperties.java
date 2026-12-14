package com.olusegunlight.wallet.limit.config;

import com.olusegunlight.wallet.user.entity.KycTier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Map;

@Validated
@ConfigurationProperties(prefix = "wallet.limits")
public record LimitsProperties(@NotNull Map<KycTier, @Valid TierLimits> tiers, @NotNull @Positive BigDecimal nightCap) {

    public TierLimits forTier(KycTier tier) {
        return tiers.get(tier);
    }

    @AssertTrue(message = "every KYC tier needs limits")
    public boolean isEveryTierConfigured() {
        return tiers != null && tiers.keySet().containsAll(EnumSet.allOf(KycTier.class));
    }

    public record TierLimits(@NotNull @Positive BigDecimal single, @NotNull @Positive BigDecimal daily) {
    }
}
