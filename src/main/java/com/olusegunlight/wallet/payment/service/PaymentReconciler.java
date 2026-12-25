package com.olusegunlight.wallet.payment.service;

import com.olusegunlight.wallet.payment.config.ReconciliationProperties;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.provider.PaymentProviderUnavailableException;
import com.olusegunlight.wallet.payment.repository.PaymentIntentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class PaymentReconciler {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciler.class);

    private final PaymentIntentRepository payments;
    private final PaymentService paymentService;
    private final PaymentCheckout paymentCheckout;
    private final ReconciliationProperties properties;
    private final Clock clock;

    public PaymentReconciler(PaymentIntentRepository payments, PaymentService paymentService,
                             PaymentCheckout paymentCheckout, ReconciliationProperties properties, Clock clock) {
        this.payments = payments;
        this.paymentService = paymentService;
        this.paymentCheckout = paymentCheckout;
        this.properties = properties;
        this.clock = clock;
    }

    public int reconcile() {
        Instant now = Instant.now(clock);
        List<PaymentIntent> unsettled = payments.findUnsettled(now.minus(properties.lookBack()),
                now.minus(properties.grace()), now.minus(properties.recheckAfter()),
                Limit.of(properties.batchSize()));
        int checked = 0;
        for (PaymentIntent payment : unsettled) {
            paymentService.markChecked(payment.getId());
            try {
                paymentCheckout.settleByReference(payment.getReference());
                checked++;
            } catch (PaymentProviderUnavailableException ex) {
                log.warn("Provider unavailable; stopping reconciliation after {} payments", checked);
                break;
            } catch (RuntimeException ex) {
                log.warn("Could not reconcile payment {}: {}", payment.getId(), ex.getMessage());
            }
        }
        return checked;
    }
}
