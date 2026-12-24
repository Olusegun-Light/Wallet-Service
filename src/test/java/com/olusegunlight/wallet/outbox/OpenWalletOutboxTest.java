package com.olusegunlight.wallet.outbox;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.outbox.entity.OutboxStatus;
import com.olusegunlight.wallet.outbox.job.OutboxRelay;
import com.olusegunlight.wallet.outbox.repository.OutboxEventRepository;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.OpenWalletHandler;
import com.olusegunlight.wallet.user.service.RegistrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OpenWalletOutboxTest {

    @Autowired
    RegistrationService registrationService;

    @Autowired
    OutboxRelay relay;

    @Autowired
    OutboxEventRepository events;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @AfterEach
    void repairTheLedger() {
        ledger.repair();
    }

    @Test
    void signingUpWhileTheLedgerIsDownStillEndsWithAWallet() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        UserAccount ada = register();
        assertThat(walletOf(ada)).isNull();

        ledger.repair();
        relay.relay();

        assertThat(walletOf(ada)).isNotNull();
        assertThat(ledger.hasAccount(walletOf(ada))).isTrue();
    }

    @Test
    void whenSignupAlreadyOpenedTheWalletTheEventChangesNothing() {
        UserAccount ada = register();
        String wallet = walletOf(ada);

        relay.relay();

        assertThat(walletOf(ada)).isEqualTo(wallet);
        assertThat(events.findByTypeAndAggregateId(OpenWalletHandler.TYPE, ada.getId()).getFirst().getStatus())
                .isEqualTo(OutboxStatus.DONE);
    }

    private UserAccount register() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        return registrationService.register(new RegisterRequest(email, "correct-horse-battery", "Ada Obi"));
    }

    private String walletOf(UserAccount user) {
        return users.findById(user.getId()).orElseThrow().getLedgerAccountId();
    }
}
