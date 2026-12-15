package com.olusegunlight.wallet.kyc.controller;

import com.olusegunlight.wallet.kyc.dto.NewTierChangeRequest;
import com.olusegunlight.wallet.kyc.dto.TierChangeResponse;
import com.olusegunlight.wallet.kyc.service.TierChangeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/tier-requests")
public class TierChangeController {

    private final TierChangeService tierChangeService;

    public TierChangeController(TierChangeService tierChangeService) {
        this.tierChangeService = tierChangeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TierChangeResponse request(@Valid @RequestBody NewTierChangeRequest body, Authentication authentication) {
        return TierChangeResponse.from(tierChangeService.request(body.userId(), body.tier(), authentication.getName()));
    }

    @PostMapping("/{id}/approve")
    public TierChangeResponse approve(@PathVariable UUID id, Authentication authentication) {
        return TierChangeResponse.from(tierChangeService.approve(id, authentication.getName()));
    }

    @PostMapping("/{id}/reject")
    public TierChangeResponse reject(@PathVariable UUID id, Authentication authentication) {
        return TierChangeResponse.from(tierChangeService.reject(id, authentication.getName()));
    }
}
