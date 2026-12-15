package com.olusegunlight.wallet.audit.dto;

import com.olusegunlight.wallet.audit.entity.AuditEvent;

import java.time.Instant;

public record AuditEventResponse(String actor, String action, String outcome, String errorType, Instant occurredAt) {

    public static AuditEventResponse from(AuditEvent event) {
        return new AuditEventResponse(event.getActor(), event.getAction(), event.getOutcome().name(),
                event.getErrorType(), event.getOccurredAt());
    }
}
