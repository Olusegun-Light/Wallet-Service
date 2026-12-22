package com.olusegunlight.wallet.payment.webhook;

import com.olusegunlight.wallet.payment.provider.FlutterwaveProperties;
import com.olusegunlight.wallet.payment.service.PaymentCheckout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks/flutterwave")
public class FlutterwaveWebhookController {

    private static final Logger log = LoggerFactory.getLogger(FlutterwaveWebhookController.class);

    private final PaymentCheckout paymentCheckout;
    private final FlutterwaveProperties properties;

    public FlutterwaveWebhookController(PaymentCheckout paymentCheckout, FlutterwaveProperties properties) {
        this.paymentCheckout = paymentCheckout;
        this.properties = properties;
    }

    @PostMapping
    public ResponseEntity<Void> receive(@RequestHeader(value = "verif-hash", required = false) String verifHash,
                                        @RequestBody FlutterwaveEvent event) {
        if (!WebhookSignature.matches(properties.webhookHash(), verifHash)) {
            log.warn("Rejected a Flutterwave webhook with a missing or wrong verif-hash");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (event.isChargeCompleted()) {
            paymentCheckout.settleByReference(event.data().txRef());
        }
        return ResponseEntity.ok().build();
    }
}
