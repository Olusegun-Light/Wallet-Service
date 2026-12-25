package com.olusegunlight.wallet.payment.provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FlutterwaveClientTest {

    private MockRestServiceServer server;
    private FlutterwaveClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new FlutterwaveClient(builder, new FlutterwaveProperties(URI.create("https://flw.test"),
                "FLWSECK_TEST-secret", "hash", URI.create("https://wallet.test/return")));
    }

    @Test
    void creatingACheckoutSendsTheReferenceAmountAndCustomerAndReturnsTheLink() {
        server.expect(requestTo("https://flw.test/v3/payments"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer FLWSECK_TEST-secret"))
                .andExpect(content().json("""
                        {"tx_ref": "pay_abc", "amount": 5000.00, "currency": "NGN",
                         "redirect_url": "https://wallet.test/return",
                         "customer": {"email": "ada@example.com", "name": "Ada Obi"}}
                        """))
                .andRespond(withSuccess("""
                        {"status": "success", "message": "Hosted Link",
                         "data": {"link": "https://checkout.flutterwave.com/v3/hosted/pay/flwlnk-123"}}
                        """, MediaType.APPLICATION_JSON));

        String link = client.createCheckout("pay_abc", new BigDecimal("5000.00"), "ada@example.com", "Ada Obi");

        assertThat(link).isEqualTo("https://checkout.flutterwave.com/v3/hosted/pay/flwlnk-123");
        server.verify();
    }

    @Test
    void verifyingByReferenceReadsStatusAmountAndCurrency() {
        server.expect(requestTo("https://flw.test/v3/transactions/verify_by_reference?tx_ref=pay_abc"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"status": "success", "message": "Transaction fetched successfully",
                         "data": {"id": 288200108, "tx_ref": "pay_abc", "flw_ref": "FLW-MOCK-1",
                                  "amount": 5000, "currency": "NGN", "charged_amount": 5000,
                                  "status": "successful", "payment_type": "card"}}
                        """, MediaType.APPLICATION_JSON));

        ProviderPayment payment = client.findByReference("pay_abc");

        assertThat(payment.isSuccessful()).isTrue();
        assertThat(payment.amount()).isEqualByComparingTo("5000.00");
        assertThat(payment.currency()).isEqualTo("NGN");
        assertThat(payment.reference()).isEqualTo("pay_abc");
    }

    @Test
    void aFlutterwave5xxOrTimeoutMeansTheProviderIsUnavailable() {
        server.expect(requestTo("https://flw.test/v3/transactions/verify_by_reference?tx_ref=pay_1"))
                .andRespond(withServerError());
        server.expect(requestTo("https://flw.test/v3/transactions/verify_by_reference?tx_ref=pay_2"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> client.findByReference("pay_1"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        assertThatThrownBy(() -> client.findByReference("pay_2"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    @Test
    void theSecretKeyNeverAppearsInToString() {
        FlutterwaveProperties properties = new FlutterwaveProperties(
                URI.create("https://flw.test"), "FLWSECK_TEST-secret", "hash",
                URI.create("https://wallet.test/return"));

        assertThat(properties.toString()).doesNotContain("FLWSECK_TEST-secret");
    }

    @Test
    void listingBanksKeepsTheCodeAndName() {
        server.expect(requestTo("https://flw.test/v3/banks/NG"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"status": "success", "message": "Banks fetched successfully",
                         "data": [{"id": 191, "code": "044", "name": "Access Bank"},
                                  {"id": 132, "code": "560", "name": "Page MFBank"}]}
                        """, MediaType.APPLICATION_JSON));

        List<Bank> banks = client.listBanks("NG");

        assertThat(banks).containsExactly(new Bank("044", "Access Bank"), new Bank("560", "Page MFBank"));
    }
}
