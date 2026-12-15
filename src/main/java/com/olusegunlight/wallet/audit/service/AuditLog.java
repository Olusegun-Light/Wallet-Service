package com.olusegunlight.wallet.audit.service;

import com.olusegunlight.wallet.audit.entity.AuditEvent;
import com.olusegunlight.wallet.audit.repository.AuditEventRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditLog {

    private final AuditEventRepository events;

    public AuditLog(AuditEventRepository events) {
        this.events = events;
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditEvent> recentFor(String actor) {
        return events.findTop50ByActorOrderByOccurredAtDesc(actor);
    }
}
