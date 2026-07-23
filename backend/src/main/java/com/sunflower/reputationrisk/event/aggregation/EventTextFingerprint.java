package com.sunflower.reputationrisk.event.aggregation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class EventTextFingerprint {
    private EventTextFingerprint() { }
    static String textForEmbedding(EventAggregationContent content) {
        return (safe(content.title()) + "\n" + safe(content.body()) + "\n" + safe(content.coreAppeal()) + "\n"
                + safe(content.businessCategory()) + "\n" + safe(content.issueCode())).trim();
    }
    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(safe(text).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
    private static String safe(String value) { return value == null ? "" : value; }
}
