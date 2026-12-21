package com.olusegunlight.wallet.payment.controller;

import com.olusegunlight.wallet.payment.dto.PaymentResponse;
import com.olusegunlight.wallet.payment.dto.StartPaymentRequest;
import com.olusegunlight.wallet.payment.service.PaymentCheckout;
import com.olusegunlight.wallet.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentCheckout paymentCheckout;

    public PaymentController(PaymentService paymentService,  PaymentCheckout paymentCheckout) {
        this.paymentService = paymentService;
        this.paymentCheckout = paymentCheckout;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse start(@Valid @RequestBody StartPaymentRequest request, Authentication authentication) {
        return PaymentResponse.from(paymentCheckout.start(authentication.getName(), request.amount()));
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable UUID id, Authentication authentication) {
        return PaymentResponse.from(paymentService.findMine(authentication.getName(), id));
    }

    @PostMapping("/{id}/cancel")
    public PaymentResponse cancel(@PathVariable UUID id, Authentication authentication) {
        return PaymentResponse.from(paymentService.cancelMine(authentication.getName(), id));
    }

    @PostMapping("/{id}/verify")
    public PaymentResponse verify(@PathVariable UUID id, Authentication authentication) {
        return PaymentResponse.from(paymentCheckout.verify(authentication.getName(), id));
    }
}
