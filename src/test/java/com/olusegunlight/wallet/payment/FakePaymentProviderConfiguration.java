package com.olusegunlight.wallet.payment;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class FakePaymentProviderConfiguration {

    @Bean
    @Primary
    FakePaymentProvider fakePaymentProvider() {
        return new FakePaymentProvider();
    }
}
