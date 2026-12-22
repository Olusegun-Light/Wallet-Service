package com.olusegunlight.wallet.ledger.client;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerKeysTest {

    private static final UUID ADA = UUID.fromString("9b2e0000-0000-0000-0000-000000000041");
    private static final UUID BOLA = UUID.fromString("c7d00000-0000-0000-0000-000000000088");

    @Test
    void aTransferKeyFitsTheLedgersLimitEvenForALongClientKey() {
        String clientKey = UUID.randomUUID().toString() + "-" + UUID.randomUUID();

        assertThat(LedgerKeys.forTransfer(ADA, clientKey)).hasSize(64);
    }

    @Test
    void theSameSenderAndKeyAlwaysGiveTheSameLedgerKey() {
        assertThat(LedgerKeys.forTransfer(ADA, "key-1")).isEqualTo(LedgerKeys.forTransfer(ADA, "key-1"));
    }

    @Test
    void differentSendersWithTheSameKeyGetDifferentLedgerKeys() {
        assertThat(LedgerKeys.forTransfer(ADA, "key-1")).isNotEqualTo(LedgerKeys.forTransfer(BOLA, "key-1"));
    }
}
