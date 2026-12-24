package com.olusegunlight.wallet.outbox.service;

import com.olusegunlight.wallet.outbox.config.OutboxProperties;
import com.olusegunlight.wallet.outbox.entity.OutboxEvent;
import com.olusegunlight.wallet.outbox.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OutboxService {

    private static final int MAX_DOUBLINGS = 10;

    private final OutboxEventRepository events;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxService(OutboxEventRepository events, OutboxProperties properties, Clock clock) {
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String type, UUID aggregateID) {
        events.save(new OutboxEvent(type, aggregateID, Instant.now(clock)));
    }

    @Transactional
    public List<OutboxEvent> claimDue() {
        Instant now = Instant.now(clock);
        List<OutboxEvent> due = events.findDueForUpdate(now, properties.batchSize());
        due.forEach(event -> event.leaseUntil(now.plus(properties.lease())));
        return due;
    }

    @Transactional
    public void markDone(UUID eventId) {
        find(eventId).complete(Instant.now(clock));
    }

    @Transactional
    public void markFailed(UUID eventId, String error) {
        OutboxEvent event = find(eventId);
        Instant now = Instant.now(clock);
        Duration delay = properties.retryDelay().multipliedBy(1L <<
                Math.min(event.getAttempts(), MAX_DOUBLINGS));
        event.recordFailure(error, now.plus(delay), properties.maxAttempts(), now);
    }

    private OutboxEvent find(UUID eventId) {
        return events.findById(eventId).orElseThrow(() -> new IllegalStateException("No outbox event " + eventId));
    }
}
