package com.olusegunlight.wallet.limit;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.support.MutableClock;
import com.olusegunlight.wallet.support.TestUsers;
import com.olusegunlight.wallet.user.entity.KycTier;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TransferLimitsTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    TestUsers testUsers;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    MutableClock clock;

    @BeforeEach
    void startAtMiddayInLagos() {
        clock.setTo(Instant.parse("2026-12-14T11:00:00Z"));
    }

    @AfterEach
    void resetTheClock() {
        clock.reset();
    }

    @Test
    void aTier1CustomerCannotSendMoreThanTheSingleLimit() {
        String ada = fundedCustomer();

        assertThat(send(testUsers.tokenFor(ada), "k1", testUsers.newCustomer(), "20000.01"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("SINGLE_LIMIT_EXCEEDED"))
                .hasPathSatisfying("$.limit", v -> v.assertThat().isEqualTo("20000.00"));
    }

    @Test
    void aTier1CustomerCannotSendMoreThanTheDailyLimit() {
        String ada = fundedCustomer();
        String bola = testUsers.newCustomer();
        String token = testUsers.tokenFor(ada);
        send(token, "k1", bola, "20000.00").exchange();
        send(token, "k2", bola, "20000.00").exchange();

        assertThat(send(token, "k3", bola, "10000.01"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("DAILY_LIMIT_EXCEEDED"));
        assertThat(send(token, "k4", bola, "10000.00")).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theDailyLimitResetsAtMidnightInLagosNotUtc() {
        String ada = fundedCustomer();
        String bola = testUsers.newCustomer();
        String token = testUsers.tokenFor(ada);
        clock.setTo(Instant.parse("2026-12-13T22:30:00Z"));
        send(token, "k1", bola, "20000.00").exchange();
        send(token, "k2", bola, "20000.00").exchange();
        send(token, "k3", bola, "10000.00").exchange();

        clock.setTo(Instant.parse("2026-12-13T22:59:00Z"));
        assertThat(send(token, "k4", bola, "1.00")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        clock.setTo(Instant.parse("2026-12-13T23:01:00Z"));
        assertThat(send(token, "k5", bola, "1.00")).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aHigherTierHasHigherLimits() {
        String ada = fundedCustomer();
        UserAccount user = users.findByEmail(ada).orElseThrow();
        user.changeKycTier(KycTier.TIER_2);
        users.save(user);

        assertThat(send(testUsers.tokenFor(ada), "k1", testUsers.newCustomer(), "50000.00"))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void aRetryStillReplaysAfterTheLimitIsReached() {
        String ada = fundedCustomer();
        String bola = testUsers.newCustomer();
        String token = testUsers.tokenFor(ada);
        send(token, "k1", bola, "20000.00").exchange();
        send(token, "k2", bola, "20000.00").exchange();
        send(token, "k3", bola, "10000.00").exchange();

        assertThat(send(token, "k3", bola, "10000.00"))
                .hasStatus(HttpStatus.CREATED)
                .headers().hasValue("Idempotent-Replayed", "true");
    }

    @Test
    void customersCanSeeTheirLimitsAndWhatIsLeftToday() {
        String ada = fundedCustomer();
        String token = testUsers.tokenFor(ada);
        send(token, "k1", testUsers.newCustomer(), "12500.50").exchange();

        assertThat(mvc.get().uri("/api/v1/me/limits").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.tier", v -> v.assertThat().isEqualTo("TIER_1"))
                .hasPathSatisfying("$.single", v -> v.assertThat().isEqualTo("20000.00"))
                .hasPathSatisfying("$.sentToday", v -> v.assertThat().isEqualTo("12500.50"))
                .hasPathSatisfying("$.remainingToday", v -> v.assertThat().isEqualTo("37499.50"));
    }

    @Test
    void atNightInLagosSingleTransfersAreCapped() {
        String ada = fundedCustomer();
        String bola = testUsers.newCustomer();
        String token = testUsers.tokenFor(ada);
        clock.setTo(Instant.parse("2026-12-13T23:30:00Z"));

        assertThat(send(token, "k1", bola, "10000.01"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("NIGHT_LIMIT_EXCEEDED"));
        assertThat(send(token, "k2", bola, "10000.00")).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theNightCapEndsAt5amLagosTime() {
        String ada = fundedCustomer();
        String bola = testUsers.newCustomer();
        String token = testUsers.tokenFor(ada);

        clock.setTo(Instant.parse("2026-12-14T03:59:00Z"));
        assertThat(send(token, "k1", bola, "15000.00")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        clock.setTo(Instant.parse("2026-12-14T04:00:00Z"));
        assertThat(send(token, "k2", bola, "15000.00")).hasStatus(HttpStatus.CREATED);
    }

    private MockMvcTester.MockMvcRequestBuilder send(String token, String key, String recipientEmail, String amount) {
        return mvc.post().uri("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"recipientEmail": "%s", "amount": "%s"}
                        """.formatted(recipientEmail, amount));
    }

    private String fundedCustomer() {
        String email = testUsers.newCustomer();
        ledger.deposit(users.findByEmail(email).orElseThrow().getLedgerAccountId(), "1000000.00");
        return email;
    }

}
