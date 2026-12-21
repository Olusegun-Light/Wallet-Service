package com.olusegunlight.wallet.payment.service;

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

    public PaymentCheckout(PaymentService paymentService, UserService userService, PaymentProvider provider) {
        this.paymentService = paymentService;
        this.userService = userService;
        this.provider = provider;
    }

    public PaymentIntent start(String email, BigDecimal amount) {
        UserAccount user = userService.findByEmail(email);
        PaymentIntent payment = paymentService.start(email, amount);
        String checkoutUrl = provider.createCheckout(payment.getReference(), amount, user.getEmail(),
                user.getFullName());
        return paymentService.attachCheckout(payment.getId(), checkoutUrl);
    }

    public PaymentIntent verify(String email, UUID paymentId) {
        PaymentIntent payment = paymentService.findMine(email, paymentId);
        if (payment.getStatus() == PaymentStatus.SUCCESSFUL || payment.getStatus() == PaymentStatus.FAILED) {
            return payment;
        }
        ProviderPayment result = provider.findByReference(payment.getReference());
        return paymentService.applyProviderResult(payment.getId(), result);
    }
}
