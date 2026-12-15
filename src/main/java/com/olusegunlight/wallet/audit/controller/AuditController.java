package com.olusegunlight.wallet.audit.controller;

import com.olusegunlight.wallet.audit.dto.AuditEventResponse;
import com.olusegunlight.wallet.audit.service.AuditLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/audit-events")
public class AuditController {

    private final AuditLog auditLog;

    public AuditController(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @GetMapping
    public List<AuditEventResponse> recent(@RequestParam String actor) {
        return auditLog.recentFor(actor).stream()
                .map(AuditEventResponse::from)
                .toList();
    }
}
