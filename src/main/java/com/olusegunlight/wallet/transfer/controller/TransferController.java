package com.olusegunlight.wallet.transfer.controller;

import com.olusegunlight.wallet.transfer.dto.SendMoneyRequest;
import com.olusegunlight.wallet.transfer.dto.TransferResponse;
import com.olusegunlight.wallet.transfer.service.SendResult;
import com.olusegunlight.wallet.transfer.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> send(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                 @Valid @RequestBody SendMoneyRequest request,
                                                 Authentication authentication) {
        SendResult result = transferService.send(authentication.getName(), idempotencyKey, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("Idempotent-Replayed", String.valueOf(result.replayed()))
                .body(TransferResponse.from(result.transfer()));
    }

    @GetMapping
    public List<TransferResponse> mine(Authentication authentication) {
        return transferService.sentBy(authentication.getName()).stream()
                .map(TransferResponse::from)
                .toList();
    }
}
