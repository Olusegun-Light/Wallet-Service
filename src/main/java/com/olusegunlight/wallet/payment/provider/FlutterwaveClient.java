package com.olusegunlight.wallet.payment.provider;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;

@Component
@EnableConfigurationProperties(FlutterwaveProperties.class)
public class FlutterwaveClient implements PaymentProvider {

    private final RestClient http;
    private final FlutterwaveProperties properties;

    public FlutterwaveClient(RestClient.Builder builder, FlutterwaveProperties properties) {
        this.properties = properties;
        this.http = builder
                .baseUrl(properties.baseUrl().toString())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.secretKey())
                .defaultStatusHandler(HttpStatusCode::is5xxServerError, (request, response) -> {
                    throw new PaymentProviderUnavailableException("Flutterwave answered " + response.getStatusCode());
                })
                .build();
    }

    @Override
    public String createCheckout(String reference, BigDecimal amount, String customerEmail, String customerName) {
        CheckoutRequest body = new CheckoutRequest(reference, amount, "NGN", properties.redirectUrl().toString(),
                new Customer(customerEmail, customerName), new Customizations("Fund your wallet"));
        CheckoutResponse response = call(() -> http.post()
                .uri("/v3/payments")
                .body(body)
                .retrieve()
                .body(CheckoutResponse.class));
        return response.data().link();
    }

    @Override
    public ProviderPayment findByReference(String reference) {
        VerifyResponse response = call(() -> http.get()
                .uri("/v3/transactions/verify_by_reference?tx_ref={reference}", reference)
                .retrieve()
                .body(VerifyResponse.class));
        VerifyResponse.Data data = response.data();
        return new ProviderPayment(data.txRef(), data.status(), data.amount(), data.currency());
    }

    @Override
    public List<Bank> listBanks(String country) {
        BanksResponse response = call(() -> http.get()
                .uri("/v3/banks/{country}", country)
                .retrieve()
                .body(BanksResponse.class));
        return response.data().stream()
                .map(bank -> new Bank(bank.code(), bank.name()))
                .toList();
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException ex) {
            throw new PaymentProviderUnavailableException("Flutterwave unreachable: " + ex.getMessage(), ex);
        }
    }

    record CheckoutRequest(@JsonProperty("tx_ref") String txRef, BigDecimal amount, String currency,
                           @JsonProperty("redirect_url") String redirectUrl, Customer customer,
                           Customizations customizations) {
    }

    record Customer(String email, String name) {
    }

    record Customizations(String title) {
    }

    record CheckoutResponse(String status, CheckoutData data) {
    }

    record CheckoutData(String link) {
    }

    record VerifyResponse(String status, Data data) {

        record Data(long id, @JsonProperty("tx_ref") String txRef, String status, BigDecimal amount,
                    String currency) {
        }
    }

    record BanksResponse(String status, List<BankData> data) {
    }

    record BankData(long id, String code, String name) {
    }
}
