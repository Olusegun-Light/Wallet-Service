package com.olusegunlight.wallet.payment.controller;

import com.olusegunlight.wallet.payment.dto.PaymentResponse;
import com.olusegunlight.wallet.payment.service.PaymentCheckout;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/payments")
public class PaymentAdminController {

    private final PaymentCheckout paymentCheckout;

    public PaymentAdminController(PaymentCheckout paymentCheckout) {
        this.paymentCheckout = paymentCheckout;
    }

    @PostMapping("/{id}/reconcile")
    public PaymentResponse reconcile(@PathVariable UUID id) {
        return PaymentResponse.from(paymentCheckout.reconcileNow(id));
    }
}
