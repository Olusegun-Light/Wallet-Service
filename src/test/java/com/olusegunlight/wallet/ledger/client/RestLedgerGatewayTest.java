package com.olusegunlight.wallet.ledger.client;

import com.olusegunlight.wallet.ledger.config.LedgerProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestLedgerGatewayTest {

    private MockRestServiceServer server;
    private RestLedgerGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new RestLedgerGateway(builder, new LedgerProperties(URI.create("http://ledger.test")));
    }

    @Test
    void openingAWalletPostsTheHandleAndName() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"handle": "abc123", "name": "Ada Obi"}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"id": "wallet:abc123", "name": "Ada Obi", "type": "LIABILITY", "currency": "NGN"}
                                """));

        LedgerAccount account = gateway.openWallet("abc123", "Ada Obi");

        assertThat(account.id()).isEqualTo("wallet:abc123");
        server.verify();
    }

    @Test
    void theBalanceAmountIsReadAsAnExactDecimal() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts/wallet%3Aabc123/balance"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"accountId": "wallet:abc123", "amount": "1250.10", "currency": "NGN"}
                        """, MediaType.APPLICATION_JSON));

        LedgerBalance balance = gateway.balanceOf("wallet:abc123");

        assertThat(balance.amount()).isEqualByComparingTo("1250.10");
        assertThat(balance.amount().scale()).isEqualTo(2);
        server.verify();
    }

    @Test
    void aLedger5xxMeansTheLedgerIsUnavailable() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts/wallet%3Aabc123/balance"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> gateway.balanceOf("wallet:abc123"))
                .isInstanceOf(LedgerUnavailableException.class);
    }

    @Test
    void aTimeoutMeansTheLedgerIsUnavailable() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts/wallet%3Aabc123/balance"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> gateway.balanceOf("wallet:abc123"))
                .isInstanceOf(LedgerUnavailableException.class)
                .hasCauseInstanceOf(ResourceAccessException.class);
    }

    @Test
    void openingAWalletThatAlreadyExistsReturnsTheExistingOne() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("""
                                {"status": 409, "code": "ACCOUNT_ALREADY_EXISTS"}
                                """));
        server.expect(requestTo("http://ledger.test/api/v1/accounts/wallet%3Aabc123"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id": "wallet:abc123", "name": "Ada Obi", "type": "LIABILITY", "currency": "NGN"}
                        """, MediaType.APPLICATION_JSON));

        LedgerAccount account = gateway.openWallet("abc123", "Ada Obi");

        assertThat(account.id()).isEqualTo("wallet:abc123");
        server.verify();
    }

    @Test
    void aLedger400IsOurBugAndIsNotHidden() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> gateway.openWallet("NOT VALID", "Ada Obi"))
                .isInstanceOf(HttpClientErrorException.BadRequest.class);
    }

    @Test
    void aTransferForwardsTheIdempotencyKeyAndSendsTheAmountAsAString() {
        server.expect(requestTo("http://ledger.test/api/v1/transactions/transfers"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "user-1:key-1"))
                .andExpect(content().json("""
                        {"fromAccountId": "wallet:a", "toAccountId": "wallet:b", "amount": "100.50"}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"id": "entry-1", "description": "Transfer", "currency": "NGN", "postings": []}
                                """));

        LedgerTransfer entry = gateway.transfer("wallet:a", "wallet:b", new BigDecimal("100.50"), "user-1:key-1");

        assertThat(entry.id()).isEqualTo("entry-1");
        server.verify();
    }

    @Test
    void aLedger422IsARejectionWithTheLedgersCode() {
        server.expect(requestTo("http://ledger.test/api/v1/transactions/transfers"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("""
                                {"status": 422, "title": "Insufficient funds",
                                 "detail": "Insufficient funds in wallet:a",
                                 "code": "INSUFFICIENT_FUNDS"}
                                """));

        assertThatThrownBy(() -> gateway.transfer("wallet:a", "wallet:b", new BigDecimal("100.00"), "k"))
                .isInstanceOfSatisfying(LedgerRejectedException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("INSUFFICIENT_FUNDS"));
    }

    @Test
    void aDepositForwardsItsIdempotencyKey() {
        server.expect(requestTo("http://ledger.test/api/v1/accounts/wallet%3Aabc123/deposits"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "payment:pay_abc"))
                .andExpect(content().json("""
                        {"amount": "5000.00"}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"accountId": "wallet:abc123", "amount": "5000.00", "currency": "NGN"}
                                """));

        gateway.deposit("wallet:abc123", new BigDecimal("5000.00"), "payment:pay_abc");

        server.verify();
    }
}
