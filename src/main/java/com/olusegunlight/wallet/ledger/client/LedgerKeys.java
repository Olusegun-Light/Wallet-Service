package com.olusegunlight.wallet.ledger.client;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

public class LedgerKeys {

    private LedgerKeys() {
    }

    public static String forTransfer(UUID senderId, String clintKey) {
        return sha256Hex("transfer:" + senderId + ":" + clintKey);
    }

    public static String forPayment(String paymentReference) {
        return "payment:" + paymentReference;
    }

    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is not available", impossible);
        }
    }
}
