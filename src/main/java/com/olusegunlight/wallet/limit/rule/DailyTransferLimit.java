package com.olusegunlight.wallet.limit.rule;

import com.olusegunlight.wallet.common.time.BusinessDay;
import com.olusegunlight.wallet.limit.config.LimitsProperties;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Order(2)
public class DailyTransferLimit implements TransferRule {

    private final LimitsProperties limits;
    private final TransferRepository transfers;

    public DailyTransferLimit(LimitsProperties limits, TransferRepository transfers) {
        this.limits = limits;
        this.transfers = transfers;
    }

    @Override
    public void check(TransferAttempt attempt) {
        BigDecimal max = limits.forTier(attempt.tier()).daily();
        BigDecimal sentToday = transfers.sumSentSince(attempt.senderId(), BusinessDay.startOf(attempt.at()));
        BigDecimal remaining = max.subtract(sentToday);
        if ( attempt.amount().compareTo(remaining) > 0) {
            throw new TransferLimitExceededException("DAILY_LIMIT_EXCEEDED",
                    "This would take you over your daily limit; you can still send "
                            + remaining.max(BigDecimal.ZERO).toPlainString() + " today", max);
        }
    }
}
