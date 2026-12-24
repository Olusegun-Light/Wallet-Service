package com.olusegunlight.wallet.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "ledger_account_id")
    private String ledgerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_tier", nullable = false)
    private KycTier kycTier;

    @Column(name = "google_subject")
    private String googleSubject;

    protected UserAccount() {}

    public UserAccount(String email, String passwordHash, String fullName, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.kycTier = KycTier.TIER_1;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getLedgerAccountId() {
        return ledgerAccountId;
    }

    public String ledgerHandle() {
        return id.toString().replace("-", "");
    }

    public void attachLedgerAccount(String accountId) {
        this.ledgerAccountId = accountId;
    }

    public KycTier getKycTier() {
        return kycTier;
    }

    public void changeKycTier(KycTier newTier) {
        this.kycTier = newTier;
    }

    public void rename(String newFullName) {
        this.fullName = newFullName;
    }

    public void linkGoogle(String subject) {
        this.googleSubject = subject;
    }

    public String getGoogleSubject() {
        return googleSubject;
    }

    public void changeRole(Role newRole) {
        this.role = newRole;
    }
}
