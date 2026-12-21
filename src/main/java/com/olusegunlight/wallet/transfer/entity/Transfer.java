package com.olusegunlight.wallet.transfer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "sender_id", nullable = false)
    private UUID senderId;

    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "ledger_entry_id")
    private String ledgerEntryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status;

    @Column(name = "failure_code")
    private String failureCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Transfer() {
    }

    public Transfer(UUID senderId, UUID recipientId, BigDecimal amount, String idempotencyKey, Instant createdAt) {
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
        this.status = TransferStatus.PENDING;
    }

    public void complete(String ledgerEntryId) {
        requirePending();
        this.ledgerEntryId = ledgerEntryId;
        this.status = TransferStatus.COMPLETED;
    }

    public void fail(String failureCode) {
        requirePending();
        this.failureCode = failureCode;
        this.status = TransferStatus.FAILED;
    }

    private void requirePending() {
        if (status != TransferStatus.PENDING) {
            throw new IllegalStateException("Transfer " + id + " is already " + status);
        }
    }

    public boolean sameRequestAs(UUID otherRecipientId, BigDecimal otherAmount) {
        return recipientId.equals(otherRecipientId) && amount.compareTo(otherAmount) == 0;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSenderId() {
        return senderId;
    }

    public UUID getRecipientId() {
        return recipientId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getLedgerEntryId() {
        return ledgerEntryId;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
