package com.olusegunlight.wallet.kyc.entity;

import com.olusegunlight.wallet.user.entity.KycTier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tier_change_requests")
public class TierChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "requested_tier", nullable = false)
    private KycTier requestedTier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status;

    @Column(name = "requested_by", nullable = false)
    private String requestedBy;

    @Column(name = "decided_by")
    private String decidedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Version
    private long version;

    protected TierChangeRequest() {
    }

    public TierChangeRequest(UUID userId, KycTier requestedTier, String requestedBy, Instant createdAt) {
        this.userId = userId;
        this.requestedTier = requestedTier;
        this.requestedBy = requestedBy;
        this.createdAt = createdAt;
        this.status = RequestStatus.PENDING;
    }

    public void approve(String checker, Instant now) {
        decide(RequestStatus.APPROVED, checker, now);
    }

    public void reject(String checker, Instant now) {
        decide(RequestStatus.REJECTED, checker, now);
    }

    private void decide(RequestStatus outcome, String checker, Instant now) {
        if (status != RequestStatus.PENDING) {
            throw new RequestAlreadyDecidedException(status);
        }
        if (requestedBy.equals(checker)) {
            throw new CannotApproveOwnRequestException();
        }
        this.status = outcome;
        this.decidedBy = checker;
        this.decidedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public KycTier getRequestedTier() {
        return requestedTier;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public long getVersion() {
        return version;
    }
}
