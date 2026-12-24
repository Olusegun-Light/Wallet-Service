package com.olusegunlight.wallet.bank.service;

import com.olusegunlight.wallet.bank.config.CacheConfig;
import com.olusegunlight.wallet.payment.provider.Bank;
import com.olusegunlight.wallet.payment.provider.PaymentProvider;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BankService {

    private final PaymentProvider provider;

    public BankService(PaymentProvider provider) {
        this.provider = provider;
    }

    @Cacheable(cacheNames = CacheConfig.BANKS, key = "#country")
    public List<Bank> banksIn(String country) {
        return provider.listBanks(country);
    }

    @CacheEvict(cacheNames = CacheConfig.BANKS, allEntries = true)
    public void refresh() {
    }
}
