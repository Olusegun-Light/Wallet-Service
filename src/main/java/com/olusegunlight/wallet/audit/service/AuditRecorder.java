package com.olusegunlight.wallet.audit.service;

import com.olusegunlight.wallet.audit.entity.AuditEvent;
import com.olusegunlight.wallet.audit.repository.AuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditRecorder {

    private final AuditEventRepository events;

    public AuditRecorder(AuditEventRepository events) {
        this.events = events;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditEvent event) {
        events.save(event);
    }
}
