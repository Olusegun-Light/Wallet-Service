package com.olusegunlight.wallet.payment.webhook;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureTest {

    @Test
    void theRightHashMatches() {
        assertThat(WebhookSignature.matches("s3cret-hash", "s3cret-hash")).isTrue();
    }

    @Test
    void aWrongOrMissingHashDoesNot() {
        assertThat(WebhookSignature.matches("s3cret-hash", "s3cret-hasH")).isFalse();
        assertThat(WebhookSignature.matches("s3cret-hash", "s3cret")).isFalse();
        assertThat(WebhookSignature.matches("s3cret-hash", null)).isFalse();
    }
}
