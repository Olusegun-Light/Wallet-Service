package com.olusegunlight.wallet.ledger.client;

import com.olusegunlight.wallet.ledger.config.LedgerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@EnableConfigurationProperties(LedgerProperties.class)
public class RestLedgerGateway implements LedgerGateway {

    private final RestClient http;

    public RestLedgerGateway(RestClient.Builder builder, LedgerProperties properties) {
        this.http = builder.baseUrl(properties.baseUrl().toString()).build();
    }

    @Override
    public LedgerAccount openWallet(String handle, String name) {
        return http.post()
                .uri("/api/v1/accounts")
                .body(new OpenWalletRequest(handle, name))
                .retrieve()
                .body(LedgerAccount.class);
    }

    @Override
    public LedgerBalance balanceOf(String accountId) {
        return http.get()
                .uri("/api/v1/accounts/{accountId}/balance", accountId)
                .retrieve()
                .body(LedgerBalance.class);
    }

    record OpenWalletRequest(String handle, String name) {
    }

}
