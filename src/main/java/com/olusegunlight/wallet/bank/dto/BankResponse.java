package com.olusegunlight.wallet.bank.dto;

import com.olusegunlight.wallet.payment.provider.Bank;

public record BankResponse(String code, String name) {

    public static BankResponse from(Bank bank) {
        return new BankResponse(bank.code(), bank.name());
    }
}
