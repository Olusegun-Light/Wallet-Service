package com.olusegunlight.wallet.balance.controller;

import com.olusegunlight.wallet.balance.dto.BalanceResponse;
import com.olusegunlight.wallet.balance.service.BalanceService;
import com.olusegunlight.wallet.common.security.Requester;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class BalanceController {

    private final BalanceService balanceService;

    public BalanceController(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping("/me/balance")
    public BalanceResponse myBalance(Authentication authentication) {
        return BalanceResponse.from(balanceService.balanceOf(authentication.getName()));
    }

    @GetMapping("/users/{id}/balance")
    public BalanceResponse balanceOfUser(@PathVariable UUID id, Authentication authentication) {
        return BalanceResponse.from(balanceService.balanceOfUser(id, Requester.from(authentication)));
    }
}
