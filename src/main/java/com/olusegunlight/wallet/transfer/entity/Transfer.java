package com.olusegunlight.wallet.transfer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    @Column(name = "ledger_entry_id", nullable = false)
    private String ledgerEntryId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Transfer() {
    }

    public Transfer(UUID senderId, UUID recipientId, BigDecimal amount, String idempotencyKey, String ledgerEntryId, Instant createdAt) {
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
        this.ledgerEntryId = ledgerEntryId;
        this.createdAt = createdAt;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
