package com.olusegunlight.wallet.kyc;

import com.olusegunlight.wallet.kyc.entity.CannotApproveOwnRequestException;
import com.olusegunlight.wallet.kyc.entity.RequestAlreadyDecidedException;
import com.olusegunlight.wallet.kyc.entity.RequestStatus;
import com.olusegunlight.wallet.kyc.entity.TierChangeRequest;
import com.olusegunlight.wallet.user.entity.KycTier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TierChangeRequestTest {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void aNewRequestIsPending() {
        assertThat(newRequest().getStatus()).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void aSecondPersonCanApprove() {
        TierChangeRequest request = newRequest();

        request.approve("checker@example.com", NOW);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(request.getDecidedBy()).isEqualTo("checker@example.com");
    }

    @Test
    void theMakerCannotApprove() {
        TierChangeRequest request = newRequest();

        assertThatThrownBy(() -> request.approve("maker@example.com", NOW))
                .isInstanceOf(CannotApproveOwnRequestException.class);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void aDecidedRequestCannotBeDecidedAgain() {
        TierChangeRequest request = newRequest();
        request.approve("checker@example.com", NOW);

        assertThatThrownBy(() -> request.approve("another-checker@example.com", NOW))
                .isInstanceOf(RequestAlreadyDecidedException.class);
        assertThat(request.getDecidedBy()).isEqualTo("checker@example.com");
    }

    private static TierChangeRequest newRequest() {
        return new TierChangeRequest(UUID.randomUUID(), KycTier.TIER_2, "maker@example.com", NOW);
    }
}
