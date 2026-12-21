package com.olusegunlight.wallet.payment;

import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import org.junit.jupiter.api.Test;

import static com.olusegunlight.wallet.payment.entity.PaymentStatus.CANCELLED;
import static com.olusegunlight.wallet.payment.entity.PaymentStatus.EXPIRED;
import static com.olusegunlight.wallet.payment.entity.PaymentStatus.FAILED;
import static com.olusegunlight.wallet.payment.entity.PaymentStatus.PENDING;
import static com.olusegunlight.wallet.payment.entity.PaymentStatus.SUCCESSFUL;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentStatusTest {

    @Test
    void aPendingPaymentCanEndInAnyWay() {
        assertThat(PENDING.canMoveTo(SUCCESSFUL)).isTrue();
        assertThat(PENDING.canMoveTo(FAILED)).isTrue();
        assertThat(PENDING.canMoveTo(EXPIRED)).isTrue();
    }

    @Test
    void anExpiredPaymentCanStillSucceedBecauseTheMoneyMayArriveLate() {
        assertThat(EXPIRED.canMoveTo(SUCCESSFUL)).isTrue();
        assertThat(EXPIRED.canMoveTo(FAILED)).isFalse();
    }

    @Test
    void aCancelledPaymentCanOnlyBecomeSuccessful() {
        assertThat(PENDING.canMoveTo(CANCELLED)).isTrue();
        assertThat(CANCELLED.canMoveTo(SUCCESSFUL)).isTrue();
        assertThat(CANCELLED.canMoveTo(FAILED)).isFalse();
        assertThat(CANCELLED.canMoveTo(EXPIRED)).isFalse();
    }

    @Test
    void successfulAndFailedAreFinal() {
        for (PaymentStatus next : PaymentStatus.values()) {
            assertThat(SUCCESSFUL.canMoveTo(next)).isFalse();
            assertThat(FAILED.canMoveTo(next)).isFalse();
        }
    }
}
