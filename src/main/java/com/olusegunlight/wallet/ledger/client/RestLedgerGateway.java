package com.olusegunlight.wallet.ledger.client;

import com.olusegunlight.wallet.ledger.config.LedgerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.function.Supplier;

@Component
@EnableConfigurationProperties(LedgerProperties.class)
public class RestLedgerGateway implements LedgerGateway {

    private static final String WALLET_ID_PREFIX = "wallet:";

    private final RestClient http;

    public RestLedgerGateway(RestClient.Builder builder, LedgerProperties properties) {
        this.http = builder
                .baseUrl(properties.baseUrl().toString())
                .defaultStatusHandler(HttpStatusCode::is5xxServerError, (request, response) -> {
                    throw new LedgerUnavailableException("Ledger answered " + response.getStatusCode());
                })
                .build();
    }

    @Override
    public LedgerAccount openWallet(String handle, String name) {
        try {
            return call(() -> http.post()
                    .uri("/api/v1/accounts")
                    .body(new OpenWalletRequest(handle, name))
                    .retrieve()
                    .body(LedgerAccount.class));
        } catch (HttpClientErrorException.Conflict alreadyOpen) {
            return call(() -> http.get()
                    .uri("/api/v1/accounts/{accountId}", WALLET_ID_PREFIX + handle)
                    .retrieve()
                    .body(LedgerAccount.class));
        }
    }

    @Override
    public LedgerBalance balanceOf(String accountId) {
        return call(() -> http.get()
                .uri("/api/v1/accounts/{accountId}/balance", accountId)
                .retrieve()
                .body(LedgerBalance.class));
    }

    @Override
    public void deposit(String accountId, BigDecimal amount, String idempotencyKey) {
        call(() -> http.post()
                .uri("/api/v1/accounts/{accountId}/deposits", accountId)
                .header("Idempotency-Key", idempotencyKey)
                .body(new DepositRequest(amount.toPlainString()))
                .retrieve()
                .toBodilessEntity());
    }

    @Override
    public LedgerTransfer transfer(String fromAccountId, String toAccountId, BigDecimal amount, String idempotencyKey) {
        try {
            return call(() -> http.post()
                    .uri("/api/v1/transactions/transfers")
                    .header("Idempotency-Key", idempotencyKey)
                    .body(new TransferRequest(fromAccountId, toAccountId, amount.toPlainString()))
                    .retrieve()
                    .body(LedgerTransfer.class));
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().value() == 422) {
                LedgerProblem problem = ex.getResponseBodyAs(LedgerProblem.class);
                throw new LedgerRejectedException(problem == null ? "UNKNOWN" : problem.code());
            }
            throw ex;
        }
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException ex) {
            throw new LedgerUnavailableException("Ledger unreachable: " + ex.getMessage(), ex);
        }
    }

    record OpenWalletRequest(String handle, String name) {
    }

    record TransferRequest(String fromAccountId, String toAccountId, String amount) {
    }

    record DepositRequest(String amount) {
    }

    record LedgerProblem(String code) {
    }

}
