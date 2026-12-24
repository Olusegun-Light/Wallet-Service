package com.olusegunlight.wallet.outbox.repository;

import com.olusegunlight.wallet.outbox.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query(value = """
            select * from outbox_events
            where status = 'PENDING' and next_attempt_at <= :now
            order by next_attempt_at
            limit :limit
            for update skip locked
            """, nativeQuery = true)

    List<OutboxEvent> findDueForUpdate(Instant now, int limit);

    List<OutboxEvent> findByTypeAndAggregateId(String type, UUID aggregateId);
}
