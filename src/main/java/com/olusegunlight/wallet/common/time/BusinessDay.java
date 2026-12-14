package com.olusegunlight.wallet.common.time;

import java.time.Instant;
import java.time.ZoneId;

public final class BusinessDay {

    public static final ZoneId LAGOS = ZoneId.of("Africa/Lagos");

    private BusinessDay() {
    }

    public static Instant startOf(Instant moment) {
        return moment.atZone(LAGOS).toLocalDate().atStartOfDay(LAGOS).toInstant();
    }
}
