package com.olusegunlight.wallet.kyc;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.kyc.entity.TierChangeRequest;
import com.olusegunlight.wallet.kyc.repository.TierChangeRequestRepository;
import com.olusegunlight.wallet.user.entity.KycTier;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TierChangeRequestLockingTest {

    @Autowired
    TierChangeRequestRepository requests;

    @Autowired
    UserAccountRepository users;

    @Test
    void twoAdminsDecidingAtTheSameMomentCannotBothWin() {
        UUID customer = users.save(new UserAccount("user-" + UUID.randomUUID() + "@example.com",
                "{noop}unused", "Test User", Role.CUSTOMER)).getId();
        UUID requestId = requests.save(new TierChangeRequest(customer, KycTier.TIER_2, "ops@example.com",
                Instant.now())).getId();

        TierChangeRequest seenByAda = requests.findById(requestId).orElseThrow();
        TierChangeRequest seenByBola = requests.findById(requestId).orElseThrow();

        seenByAda.approve("ada-admin@example.com", Instant.now());
        requests.save(seenByAda);

        seenByBola.approve("bola-admin@example.com", Instant.now());
        assertThatThrownBy(() -> requests.save(seenByBola))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        TierChangeRequest stored = requests.findById(requestId).orElseThrow();
        assertThat(stored.getDecidedBy()).isEqualTo("ada-admin@example.com");
        assertThat(stored.getVersion()).isEqualTo(1);
    }
}
