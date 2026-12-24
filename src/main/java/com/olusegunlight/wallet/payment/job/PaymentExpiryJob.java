package com.olusegunlight.wallet.payment.job;

import com.olusegunlight.wallet.common.lock.JobLock;
import com.olusegunlight.wallet.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class PaymentExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryJob.class);
    private static final String LOCK_NAME = "payment-expiry";
    private static final Duration MAX_RUN_TIME = Duration.ofSeconds(50);

    private final PaymentService paymentService;
    private final JobLock jobLock;

    public PaymentExpiryJob(PaymentService paymentService, JobLock jobLock) {
        this.paymentService = paymentService;
        this.jobLock = jobLock;
    }

    @Scheduled(fixedDelayString = "${wallet.payments.expiry-check}")
    public void expireOverduePayments() {
        jobLock.runExclusively(LOCK_NAME, MAX_RUN_TIME, () -> {
            int expired = paymentService.expireOverdue();
            if (expired > 0) {
                log.info("Expired {} overdue payment intents", expired);
            }
        });
    }
}
