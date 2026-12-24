package com.olusegunlight.wallet.bank.controller;

import com.olusegunlight.wallet.bank.dto.BankResponse;
import com.olusegunlight.wallet.bank.service.BankService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/banks")
public class BankController {

    private final BankService bankService;

    public BankController(BankService bankService) {
        this.bankService = bankService;
    }

    @GetMapping
    public List<BankResponse> nigerianBanks() {
        return bankService.banksIn("NG").stream()
                .map(BankResponse::from)
                .toList();
    }
}
