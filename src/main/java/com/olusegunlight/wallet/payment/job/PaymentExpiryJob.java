package com.olusegunlight.wallet.payment.job;

import com.olusegunlight.wallet.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryJob.class);

    private final PaymentService paymentService;

    public PaymentExpiryJob(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Scheduled(fixedDelayString = "${wallet.payments.expiry-check}")
    public void expireOverduePayments() {
        int expired = paymentService.expireOverdue();
        if (expired > 0) {
            log.info("Expired {} overdue payment intents", expired);
        }
    }
}
