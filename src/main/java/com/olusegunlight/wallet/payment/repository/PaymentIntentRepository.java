package com.olusegunlight.wallet.payment.repository;

import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentIntentRepository extends JpaRepository<PaymentIntent, UUID> {

    Optional<PaymentIntent> findByIdAndUserId(UUID id, UUID userId);

    Optional<PaymentIntent> findByReference(String reference);

    @Modifying
    @Query("""
            update PaymentIntent p
            set p.status = com.olusegunlight.wallet.payment.entity.PaymentStatus.EXPIRED, p.version = p.version + 1
            where p.status = com.olusegunlight.wallet.payment.entity.PaymentStatus.PENDING and p.expiresAt <= :now
            """)
    int expireOverdue(Instant now);

    @Query("""
            select p from PaymentIntent p
            where p.status in (com.olusegunlight.wallet.payment.entity.PaymentStatus.PENDING,
                               com.olusegunlight.wallet.payment.entity.PaymentStatus.EXPIRED,
                               com.olusegunlight.wallet.payment.entity.PaymentStatus.CANCELLED)
              and p.createdAt between :from and :to
              and (p.lastCheckedAt is null or p.lastCheckedAt < :checkedBefore)
            order by p.createdAt
            """)
    List<PaymentIntent> findUnsettled(Instant from, Instant to, Instant checkedBefore, Limit limit);
}
