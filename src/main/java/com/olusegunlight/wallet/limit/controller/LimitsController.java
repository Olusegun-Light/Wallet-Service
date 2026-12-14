package com.olusegunlight.wallet.limit.controller;

import com.olusegunlight.wallet.limit.dto.LimitsResponse;
import com.olusegunlight.wallet.limit.service.LimitsService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/limits")
public class LimitsController {

    private final LimitsService limitsService;

    public LimitsController(LimitsService limitsService) {
        this.limitsService = limitsService;
    }

    @GetMapping
    public LimitsResponse myLimits(Authentication authentication) {
        return limitsService.limitsOf(authentication.getName());
    }
}
