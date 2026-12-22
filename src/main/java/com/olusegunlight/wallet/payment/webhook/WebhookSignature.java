package com.olusegunlight.wallet.payment.webhook;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class WebhookSignature {

    private WebhookSignature() {
    }

    public static boolean matches(String expected, String provided) {
        if (provided == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
