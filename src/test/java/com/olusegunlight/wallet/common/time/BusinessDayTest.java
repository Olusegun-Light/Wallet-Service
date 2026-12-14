package com.olusegunlight.wallet.common.time;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessDayTest {

    @Test
    void aLagosDayStartsAt2300UtcTheEveningBefore() {
        assertThat(BusinessDay.startOf(Instant.parse("2026-12-13T12:00:00Z")))
                .isEqualTo(Instant.parse("2026-12-12T23:00:00Z"));
    }

    @Test
    void at2330UtcItIsAlreadyTomorrowInLagos() {
        assertThat(BusinessDay.startOf(Instant.parse("2026-12-13T23:30:00Z")))
                .isEqualTo(Instant.parse("2026-12-13T23:00:00Z"));
    }
}
