package com.olusegunlight.wallet.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_intents")
public class PaymentIntent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "checkout_url")
    private String checkoutUrl;

    @Column(name = "credited_at")
    private Instant creditedAt;

    @Version
    private long version;

    protected PaymentIntent() {
    }

    public PaymentIntent(UUID userId, BigDecimal amount, String reference, Instant createdAt, Instant expiresAt) {
        this.userId = userId;
        this.amount = amount;
        this.reference = reference;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.status = PaymentStatus.PENDING;
    }

    public void attachCheckout(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
    }

    public void succeed(Instant now) {
        moveTo(PaymentStatus.SUCCESSFUL);
        this.completedAt = now;
    }

    public void fail(String reason, Instant now) {
        moveTo(PaymentStatus.FAILED);
        this.failureReason = reason;
        this.completedAt = now;
    }

    public void cancel(Instant now) {
        moveTo(PaymentStatus.CANCELLED);
        this.completedAt = now;
    }

    public void markCredited(Instant now) {
        if (status != PaymentStatus.SUCCESSFUL || creditedAt != null) {
            throw new IllegalStateException("Payment " + id + " cannot be credited in state " + status);
        }
        this.creditedAt = now;
    }

    public void markChecked(Instant now) {
        this.lastCheckedAt = now;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public boolean isCredited() {
        return creditedAt != null;
    }

    private void moveTo(PaymentStatus next) {
        if (!status.canMoveTo(next)) {
            throw new IllegalPaymentTransitionException(status, next);
        }
        this.status = next;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getReference() {
        return reference;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public long getVersion() {
        return version;
    }
}
