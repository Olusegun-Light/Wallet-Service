package com.olusegunlight.wallet.outbox.job;

import com.olusegunlight.wallet.outbox.config.OutboxProperties;
import com.olusegunlight.wallet.outbox.entity.OutboxEvent;
import com.olusegunlight.wallet.outbox.service.OutboxHandler;
import com.olusegunlight.wallet.outbox.service.OutboxService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxService outbox;
    private final Map<String, OutboxHandler> handlers;
    private final OutboxProperties properties;

    public OutboxRelay(OutboxService outbox, List<OutboxHandler> handlers,
                       OutboxProperties properties) {
        this.outbox = outbox;
        this.handlers = handlers.stream().collect(Collectors.toMap(OutboxHandler::type, Function.identity()));
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${wallet.outbox.poll-interval}" )
    public void relay() {
        List<OutboxEvent> batch;
        do {
            batch = outbox.claimDue();
            batch.forEach(this::process);
        } while (batch.size() == properties.batchSize());
    }

    private void process(OutboxEvent event) {
        OutboxHandler handler = handlers.get(event.getType());
        if (handler == null) {
            outbox.markFailed(event.getId(), "No handler for type " + event.getType());
            return;
        }

        try {
            handler.handle(event.getAggregateId());
            outbox.markDone(event.getId());
        } catch (RuntimeException ex) {
            log.warn("Outbox event {} ({}) failed: {}", event.getId(), event.getType(), ex.getMessage());
            outbox.markFailed(event.getId(), ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }
}
