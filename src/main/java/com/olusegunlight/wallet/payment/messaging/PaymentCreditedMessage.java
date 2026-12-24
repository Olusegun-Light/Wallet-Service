package com.olusegunlight.wallet.payment.messaging;

import java.util.UUID;

public record PaymentCreditedMessage(UUID paymentId, UUID userId, String amount) {
}
