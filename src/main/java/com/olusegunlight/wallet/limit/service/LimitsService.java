package com.olusegunlight.wallet.limit.service;

import com.olusegunlight.wallet.common.time.BusinessDay;
import com.olusegunlight.wallet.limit.config.LimitsProperties;
import com.olusegunlight.wallet.limit.config.LimitsProperties.TierLimits;
import com.olusegunlight.wallet.limit.dto.LimitsResponse;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class LimitsService {

    private final UserAccountRepository users;
    private final TransferRepository transfers;
    private final LimitsProperties limits;
    private final Clock clock;

    public LimitsService(UserAccountRepository users, TransferRepository transfers,
                         LimitsProperties limits, Clock clock) {
        this.users = users;
        this.transfers = transfers;
        this.limits = limits;
        this.clock = clock;
    }

    public LimitsResponse limitsOf(String email) {
        UserAccount user = users.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user found with that email"));
        TierLimits tierLimits = limits.forTier(user.getKycTier());
        BigDecimal sentToday = transfers.sumSentSince(user.getId(), BusinessDay.startOf(Instant.now(clock)));
        BigDecimal remaining = tierLimits.daily().subtract(sentToday).max(BigDecimal.ZERO);
        return new LimitsResponse(user.getKycTier().name(), tierLimits.single().toPlainString(),
                tierLimits.daily().toPlainString(), sentToday.toPlainString(), remaining.toPlainString());
    }
}
