package com.olusegunlight.wallet.payment.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({PaymentProperties.class, ReconciliationProperties.class})
public class PaymentConfig {
}
