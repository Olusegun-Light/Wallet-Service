package com.olusegunlight.wallet.transfer.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(TransferRateProperties.class)
public class TransferConfig {
}
