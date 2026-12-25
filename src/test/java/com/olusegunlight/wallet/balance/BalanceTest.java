package com.olusegunlight.wallet.balance;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import com.olusegunlight.wallet.support.TestUsers;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BalanceTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    TestUsers testUsers;

    @Autowired
    UserAccountRepository users;

    @Autowired
    InMemoryLedgerGateway ledger;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void signingUpOpensALedgerWallet() {
        String email = testUsers.newCustomer();

        UserAccount user = users.findByEmail(email).orElseThrow();
        assertThat(user.getLedgerAccountId()).isEqualTo("wallet:" + user.ledgerHandle());
        assertThat(ledger.hasAccount(user.getLedgerAccountId())).isTrue();
    }

    @Test
    void aCustomerSeesTheirBalanceFromTheLedger() {
        String email = testUsers.newCustomer();
        ledger.deposit(users.findByEmail(email).orElseThrow().getLedgerAccountId(), "1250.50");

        assertThat(mvc.get().uri("/api/v1/me/balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(email)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("1250.50"))
                .hasPathSatisfying("$.currency", v -> v.assertThat().isEqualTo("NGN"));
    }

    @Test
    void aUserWithoutALedgerWalletGets404() {
        String email = testUsers.newCustomer();
        UserAccount user = users.findByEmail(email).orElseThrow();
        user.attachLedgerAccount(null);
        users.save(user);

        assertThat(mvc.get().uri("/api/v1/me/balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(email)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("WALLET_NOT_FOUND"));
    }

    @Test
    void aCustomerCanReadTheirOwnBalanceById() {
        String email = testUsers.newCustomer();
        UserAccount user = users.findByEmail(email).orElseThrow();
        ledger.deposit(user.getLedgerAccountId(), "40.00");

        assertThat(balanceOfUser(user.getId(), testUsers.tokenFor(email)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("40.00"));
    }

    @Test
    void aCustomerCannotReadSomeoneElsesBalance() {
        String bolaEmail = testUsers.newCustomer();
        String adaEmail = testUsers.newCustomer();
        UUID bolaId = users.findByEmail(bolaEmail).orElseThrow().getId();

        assertThat(balanceOfUser(bolaId, testUsers.tokenFor(adaEmail)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> v.assertThat().isEqualTo("USER_NOT_FOUND"));
    }

    @Test
    void opsCanReadAnyCustomersBalance() {
        String customerEmail = testUsers.newCustomer();
        UserAccount customer = users.findByEmail(customerEmail).orElseThrow();
        ledger.deposit(customer.getLedgerAccountId(), "7.25");

        assertThat(balanceOfUser(customer.getId(), testUsers.newStaffToken(Role.OPS)))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.amount", v -> v.assertThat().isEqualTo("7.25"));
    }

    @Test
    void withoutATokenIs401() {
        assertThat(mvc.get().uri("/api/v1/me/balance")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MockMvcTester.MockMvcRequestBuilder balanceOfUser(UUID userId, String token) {
        return mvc.get().uri("/api/v1/users/{id}/balance", userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

}
