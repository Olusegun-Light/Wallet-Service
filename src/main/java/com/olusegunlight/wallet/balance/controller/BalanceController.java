package com.olusegunlight.wallet.balance.controller;

import com.olusegunlight.wallet.balance.dto.BalanceResponse;
import com.olusegunlight.wallet.balance.service.BalanceService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/balance")
public class BalanceController {

    private final BalanceService balanceService;

    public BalanceController(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping
    public BalanceResponse myBalance(Authentication authentication) {
        return BalanceResponse.from(balanceService.balanceOf(authentication.getName()));
    }
}
