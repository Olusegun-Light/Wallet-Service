package com.olusegunlight.wallet.payment.service;

import com.olusegunlight.wallet.balance.service.WalletNotFoundException;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerKeys;
import com.olusegunlight.wallet.payment.entity.PaymentIntent;
import com.olusegunlight.wallet.payment.entity.PaymentStatus;
import com.olusegunlight.wallet.payment.provider.PaymentProvider;
import com.olusegunlight.wallet.payment.provider.ProviderPayment;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.service.UserService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class PaymentCheckout {

    private final PaymentService paymentService;
    private final UserService userService;
    private final PaymentProvider provider;
    private final LedgerGateway ledger;

    public PaymentCheckout(PaymentService paymentService, UserService userService,
                           PaymentProvider provider, LedgerGateway ledger) {
        this.paymentService = paymentService;
        this.userService = userService;
        this.provider = provider;
        this.ledger = ledger;
    }

    public PaymentIntent start(String email, BigDecimal amount) {
        UserAccount user = userService.findByEmail(email);
        PaymentIntent payment = paymentService.start(email, amount);
        String checkoutUrl = provider.createCheckout(payment.getReference(), amount, user.getEmail(),
                user.getFullName());
        return paymentService.attachCheckout(payment.getId(), checkoutUrl);
    }

    public PaymentIntent verify(String email, UUID paymentId) {
        return settle(paymentService.findMine(email, paymentId));
    }

    public PaymentIntent reconcileNow(UUID paymentId) {
        return settle(paymentService.findById(paymentId));
    }

    public void settleByReference(String reference) {
        paymentService.findByReference(reference).ifPresent(this::settle);
    }

    public void creditIfDue(UUID paymentId) {
        PaymentIntent payment = paymentService.findById(paymentId);
        if (payment.getStatus() == PaymentStatus.SUCCESSFUL && !payment.isCredited()) {
            credit(payment);
        }
    }

    private PaymentIntent settle(PaymentIntent payment) {
        if (payment.getStatus() == PaymentStatus.FAILED || payment.isCredited()) {
            return payment;
        }
        if (payment.getStatus() != PaymentStatus.SUCCESSFUL) {
            ProviderPayment result = provider.findByReference(payment.getReference());
            payment = paymentService.applyProviderResult(payment.getId(), result);
        }
        if (payment.getStatus() == PaymentStatus.SUCCESSFUL) {
            payment = credit(payment);
        }
        return payment;
    }

    private PaymentIntent credit(PaymentIntent payment) {
        String walletId = userService.findById(payment.getUserId()).getLedgerAccountId();
        if (walletId == null) {
            throw new WalletNotFoundException();
        }
        ledger.deposit(walletId, payment.getAmount(), LedgerKeys.forPayment(payment.getReference()));
        return paymentService.markCredited(payment.getId());
    }
}
