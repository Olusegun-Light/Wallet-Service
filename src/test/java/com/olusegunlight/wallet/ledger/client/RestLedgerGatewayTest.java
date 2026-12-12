package com.olusegunlight.wallet.ledger.client;

import com.olusegunlight.wallet.ledger.config.LedgerProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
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
}
