package com.olusegunlight.wallet.limit.rule;

import com.olusegunlight.wallet.common.time.BusinessDay;
import com.olusegunlight.wallet.limit.config.LimitsProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalTime;

@Component
@Order(3)
public class NightTimeCap implements TransferRule {

    private static final LocalTime NIGHT_ENDS = LocalTime.of(5, 0);

    private final LimitsProperties limits;

    public NightTimeCap(LimitsProperties limits) {
        this.limits = limits;
    }

    @Override
    public void check(TransferAttempt attempt) {
        LocalTime lagosTime = attempt.at().atZone(BusinessDay.LAGOS).toLocalTime();
        BigDecimal cap = limits.nightCap();
        if (lagosTime.isBefore(NIGHT_ENDS) && attempt.amount().compareTo(cap) > 0) {
            throw new TransferLimitExceededException("NIGHT_LIMIT_EXCEEDED",
                    "Between midnight and 5am you can send at most " + cap.toPlainString() + " per transfer", cap);
        }
    }
}
