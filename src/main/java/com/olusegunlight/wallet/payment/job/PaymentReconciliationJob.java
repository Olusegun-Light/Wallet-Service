package com.olusegunlight.wallet.payment.job;

import com.olusegunlight.wallet.common.lock.JobLock;
import com.olusegunlight.wallet.payment.service.PaymentReconciler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class PaymentReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationJob.class);
    private static final String LOCK_NAME = "payment-reconciliation";
    private static final Duration MAX_RUN_TIME = Duration.ofMinutes(8);

    private final PaymentReconciler reconciler;
    private final JobLock jobLock;

    public PaymentReconciliationJob(PaymentReconciler reconciler, JobLock jobLock) {
        this.reconciler = reconciler;
        this.jobLock = jobLock;
    }

    @Scheduled(fixedDelayString = "${wallet.payments.reconciliation.every}")
    public void reconcileStuckPayments() {
        jobLock.runExclusively(LOCK_NAME, MAX_RUN_TIME, () -> {
            int checked = reconciler.reconcile();
            if (checked > 0) {
                log.info("Reconciled {} unsettled payments with the provider", checked);
            }
        });
    }
}
