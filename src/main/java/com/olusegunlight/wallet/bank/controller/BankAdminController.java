package com.olusegunlight.wallet.bank.controller;

import com.olusegunlight.wallet.bank.service.BankService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/banks")
public class BankAdminController {

    private final BankService bankService;

    public BankAdminController(BankService bankService) {
        this.bankService = bankService;
    }

    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refresh() {
        bankService.refresh();
    }
}
