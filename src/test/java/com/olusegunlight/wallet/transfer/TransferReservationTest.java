package com.olusegunlight.wallet.transfer;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerRejectedException;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.limit.rule.TransferLimitExceededException;
import com.olusegunlight.wallet.support.MutableClock;
import com.olusegunlight.wallet.transfer.dto.SendMoneyRequest;
import com.olusegunlight.wallet.transfer.entity.TransferStatus;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import com.olusegunlight.wallet.transfer.service.TransferService;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.service.RegistrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TransferReservationTest {

    @Autowired
    TransferService transferService;

    @Autowired
    RegistrationService registrationService;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    MutableClock clock;

    @Autowired
    TransferRepository transfers;

    @BeforeEach
    void startAtMiddayInLagos() {
        clock.setTo(Instant.parse("2026-12-14T11:00:00Z"));
    }

    @AfterEach
    void resetTheClockAndTheLedger() {
        clock.reset();
        ledger.repair();
    }

    @Test
    void parallelTransfersCannotTogetherExceedTheDailyLimit() throws Exception {
        UserAccount ada = register();
        UserAccount bola = register();
        ledger.deposit(ada.getLedgerAccountId(), "1000000.00");
        ledger.slowDownBy(Duration.ofMillis(50));

        int attempts = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(attempts)) {
            for (int i = 0; i < attempts; i++) {
                String key = "race-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        transferService.send(ada.getEmail(), key,
                                new SendMoneyRequest(bola.getEmail(), new BigDecimal("10000.00")));
                        return true;
                    } catch (TransferLimitExceededException limitHit) {
                        return false;
                    }
                }));
            }
            start.countDown();
        }

        long succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }
        assertThat(succeeded).isEqualTo(5);
        assertThat(ledger.balance(bola.getLedgerAccountId())).isEqualByComparingTo("50000.00");
    }

    @Test
    void aRejectedTransferIsRecordedAsFailedAndARetryGetsTheSameAnswer() {
        UserAccount ada = register();
        UserAccount bola = register();
        SendMoneyRequest request = new SendMoneyRequest(bola.getEmail(), new BigDecimal("100.00"));

        assertThatThrownBy(() -> transferService.send(ada.getEmail(), "k1", request))
                .isInstanceOf(LedgerRejectedException.class);
        assertThat(statusOf(ada, "k1")).isEqualTo(TransferStatus.FAILED);

        ledger.deposit(ada.getLedgerAccountId(), "1000.00");
        assertThatThrownBy(() -> transferService.send(ada.getEmail(), "k1", request))
                .isInstanceOfSatisfying(LedgerRejectedException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("INSUFFICIENT_FUNDS"));
        assertThat(ledger.balance(bola.getLedgerAccountId())).isEqualByComparingTo("0.00");
    }

    @Test
    void aTransferCutShortByALedgerOutageCompletesWhenRetried() {
        UserAccount ada = register();
        UserAccount bola = register();
        ledger.deposit(ada.getLedgerAccountId(), "1000.00");
        SendMoneyRequest request = new SendMoneyRequest(bola.getEmail(), new BigDecimal("100.00"));
        ledger.breakWith(new LedgerUnavailableException("ledger down"));

        assertThatThrownBy(() -> transferService.send(ada.getEmail(), "k1", request))
                .isInstanceOf(LedgerUnavailableException.class);
        assertThat(statusOf(ada, "k1")).isEqualTo(TransferStatus.PENDING);

        ledger.repair();
        transferService.send(ada.getEmail(), "k1", request);

        assertThat(statusOf(ada, "k1")).isEqualTo(TransferStatus.COMPLETED);
        assertThat(ledger.balance(bola.getLedgerAccountId())).isEqualByComparingTo("100.00");
    }

    private TransferStatus statusOf(UserAccount sender, String key) {
        return transfers.findBySenderIdAndIdempotencyKey(sender.getId(), key).orElseThrow().getStatus();
    }

    private UserAccount register() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        return registrationService.register(new RegisterRequest(email, "correct-horse-battery", "Ada Obi"));
    }
}
