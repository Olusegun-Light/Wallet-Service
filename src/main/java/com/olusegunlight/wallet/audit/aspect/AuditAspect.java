package com.olusegunlight.wallet.audit.aspect;

import com.olusegunlight.wallet.audit.annotation.Audited;
import com.olusegunlight.wallet.audit.entity.AuditEvent;
import com.olusegunlight.wallet.audit.entity.AuditEvent.Outcome;
import com.olusegunlight.wallet.audit.service.AuditRecorder;
import jakarta.validation.constraints.Null;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Aspect
@Component
@Order(0)
public class AuditAspect {

    private final AuditRecorder recorder;
    private final Clock clock;

    public AuditAspect(AuditRecorder recorder, Clock clock) {
        this.recorder = recorder;
        this.clock = clock;
    }

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        String actor = currentActor();
        try {
            Object result = joinPoint.proceed();
            recorder.record(new AuditEvent(actor, audited.action(), Outcome.SUCCESS, null, Instant.now(clock)));
            return result;
        } catch (Throwable failure) {
            recorder.record(new AuditEvent(actor, audited.action(), Outcome.FAILURE,
                    failure.getClass().getSimpleName(), Instant.now(clock)));
            throw failure;
        }
    }

    private static String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "anonymous" : authentication.getName();
    }
}
