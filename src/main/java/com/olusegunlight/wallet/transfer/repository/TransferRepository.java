package com.olusegunlight.wallet.transfer.repository;

import com.olusegunlight.wallet.transfer.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    Optional<Transfer> findBySenderIdAndIdempotencyKey(UUID senderId, String idempotencyKey);

    List<Transfer> findBySenderIdOrderByCreatedAtDesc(UUID senderId);
}
