package com.olusegunlight.wallet.user;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.job.WalletProvisioningJob;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.RegistrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class WalletProvisioningJobTest {

    @Autowired
    WalletProvisioningJob job;

    @Autowired
    RegistrationService registrationService;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    StringRedisTemplate redis;

    @AfterEach
    void repairTheLedger() {
        ledger.repair();
        redis.delete("lock:wallet-provisioning");
    }

    @Test
    void customersWhoSignedUpDuringAnOutageGetTheirWalletsLater() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        UserAccount ada = register();
        UserAccount bola = register();
        ledger.repair();

        job.openMissingWallets();

        assertThat(walletOf(ada)).isNotNull();
        assertThat(walletOf(bola)).isNotNull();
        assertThat(ledger.hasAccount(walletOf(ada))).isTrue();
    }

    @Test
    void whileTheLedgerIsStillDownTheJobGivesUpQuietlyAndTriesNextTime() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        UserAccount ada = register();

        job.openMissingWallets();

        assertThat(walletOf(ada)).isNull();
    }

    @Test
    void staffAccountsAreLeftAlone() {
        UserAccount ops = users.save(new UserAccount("ops-" + UUID.randomUUID() + "@example.com", "{noop}unused",
                "Staff Member", Role.OPS));

        job.openMissingWallets();

        assertThat(walletOf(ops)).isNull();
    }

    @Test
    void whileAnotherInstanceHoldsTheLockThisOneSkipsTheRun() {
        ledger.breakWith(new LedgerUnavailableException("ledger down"));
        UserAccount ada = register();
        ledger.repair();
        redis.opsForValue().set("lock:wallet-provisioning", "another-instance", Duration.ofMinutes(1));

        job.openMissingWallets();
        assertThat(walletOf(ada)).isNull();

        redis.delete("lock:wallet-provisioning");
        job.openMissingWallets();
        assertThat(walletOf(ada)).isNotNull();
    }

    private UserAccount register() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        return registrationService.register(new RegisterRequest(email, "correct-horse-battery", "Ada Obi"));
    }

    private String walletOf(UserAccount user) {
        return users.findById(user.getId()).orElseThrow().getLedgerAccountId();
    }
}
