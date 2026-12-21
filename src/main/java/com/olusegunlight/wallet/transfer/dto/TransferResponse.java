package com.olusegunlight.wallet.transfer.dto;

import com.olusegunlight.wallet.transfer.entity.Transfer;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(UUID id, UUID recipientId, String amount, String status, String failureCode,
                               Instant createdAt) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(transfer.getId(), transfer.getRecipientId(),
                transfer.getAmount().toPlainString(), transfer.getStatus().name(), transfer.getFailureCode(),
                transfer.getCreatedAt());
    }
}
