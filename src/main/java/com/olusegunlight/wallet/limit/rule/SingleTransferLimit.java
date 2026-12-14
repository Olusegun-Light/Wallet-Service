package com.olusegunlight.wallet.limit.rule;

import com.olusegunlight.wallet.limit.config.LimitsProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Order(1)
public class SingleTransferLimit implements TransferRule {

    private final LimitsProperties limits;

    public SingleTransferLimit(LimitsProperties limits) {
        this.limits = limits;
    }

    @Override
    public void check(TransferAttempt attempt) {
        BigDecimal max = limits.forTier(attempt.tier()).single();
        if (attempt.amount().compareTo(max) > 0) {
            throw new TransferLimitExceededException("SINGLE_LIMIT_EXCEEDED",
                    "Your KYC tier allows at most " + max.toPlainString() + " per transfer", max);
        }
    }
}
