package com.olusegunlight.wallet.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record StartPaymentRequest(
        @NotNull @DecimalMin("100.00") @Digits(integer = 13, fraction = 2) BigDecimal
        amount) {
}
