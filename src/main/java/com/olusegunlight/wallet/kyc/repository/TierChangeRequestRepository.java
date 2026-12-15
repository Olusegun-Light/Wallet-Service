package com.olusegunlight.wallet.kyc.repository;

import com.olusegunlight.wallet.kyc.entity.TierChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TierChangeRequestRepository extends JpaRepository<TierChangeRequest, UUID> {
}
