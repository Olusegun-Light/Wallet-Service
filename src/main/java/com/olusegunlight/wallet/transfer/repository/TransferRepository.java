package com.olusegunlight.wallet.transfer.repository;

import com.olusegunlight.wallet.transfer.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    Optional<Transfer> findBySenderIdAndIdempotencyKey(UUID senderId, String idempotencyKey);

    List<Transfer> findBySenderIdOrderByCreatedAtDesc(UUID senderId);

    @Query("""
            select coalesce(sum(t.amount), 0) from Transfer t
            where t.senderId = :senderId and t.createdAt >= :since
              and t.status <> com.olusegunlight.wallet.transfer.entity.TransferStatus.FAILED
            """)
    BigDecimal sumSentSince(UUID senderId, Instant since);
}
