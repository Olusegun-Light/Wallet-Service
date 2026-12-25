package com.olusegunlight.wallet.payment.service;

import com.olusegunlight.wallet.outbox.service.OutboxService;
import com.olusegunlight.wallet.payment.config.PaymentProperties;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.messaging.PaymentCreditedPublisher;
import com.olusegunlight.wallet.payment.provider.ProviderPayment;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentIntentRepository payments;
    private final UserService userService;
    private final PaymentProperties properties;
    private final OutboxService outbox;
    private final Clock clock;

    public PaymentService(PaymentIntentRepository payments, UserService userService, PaymentProperties properties,
                          OutboxService outbox, Clock clock) {
        this.payments = payments;
        this.userService = userService;
        this.properties = properties;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public PaymentIntent start(String email, BigDecimal amount) {
        UserAccount user = userService.findByEmail(email);
        Instant now = Instant.now(clock);
        String reference = "pay_" + UUID.randomUUID().toString().replace("-", "");
        return payments.save(new PaymentIntent(user.getId(), amount, reference, now, now.plus(properties.ttl())));
    }

    @Transactional(readOnly = true)
    public PaymentIntent findById(UUID paymentId) {
        return payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    @Transactional(readOnly = true)
    public PaymentIntent findMine(String email, UUID paymentId) {
        UserAccount user = userService.findByEmail(email);
        return payments.findByIdAndUserId(paymentId, user.getId())
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    @Transactional
    public PaymentIntent cancelMine(String email, UUID paymentId) {
        PaymentIntent payment = findMine(email, paymentId);
        payment.cancel(Instant.now(clock));
        return payment;
    }

    @Transactional
    public PaymentIntent markSuccessful(UUID paymentId) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        succeed(payment, Instant.now(clock));
        return payment;
    }

    @Transactional
    public PaymentIntent markFailed(UUID paymentId, String reason) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        payment.fail(reason, Instant.now(clock));
        return payment;
    }

    @Transactional
    public PaymentIntent attachCheckout(UUID paymentId, String checkoutUrl) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        payment.attachCheckout(checkoutUrl);
        return payment;
    }

    @Transactional
    public PaymentIntent applyProviderResult(UUID paymentId, ProviderPayment result) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        if (payment.getStatus() == PaymentStatus.SUCCESSFUL || payment.getStatus() == PaymentStatus.FAILED) {
            return payment;
        }
        Instant now = Instant.now(clock);
        if (result.isSuccessful()) {
            if (payment.getAmount().compareTo(result.amount()) == 0 && "NGN".equals(result.currency())) {
                succeed(payment, now);
            } else {
                payment.fail("AMOUNT_MISMATCH", now);
            }
        } else if (result.isFailed()) {
            payment.fail("DECLINED_BY_PROVIDER", now);
        }
        return payment;
    }

    @Transactional
    public PaymentIntent markCredited(UUID paymentId) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        if (!payment.isCredited()) {
            payment.markCredited(Instant.now(clock));
            outbox.enqueue(PaymentCreditedPublisher.TYPE, payment.getId());
        }
        return payment;
    }

    @Transactional
    public void markChecked(UUID paymentId) {
        PaymentIntent payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        payment.markChecked(Instant.now(clock));
    }

    @Transactional
    public int expireOverdue() {
        return payments.expireOverdue(Instant.now(clock));
    }

    @Transactional(readOnly = true)
    public Optional<PaymentIntent> findByReference(String reference) {
        return payments.findByReference(reference);
    }

    private void succeed(PaymentIntent payment, Instant now) {
        payment.succeed(now);
        outbox.enqueue(CreditPaymentHandler.TYPE, payment.getId());
    }
}
