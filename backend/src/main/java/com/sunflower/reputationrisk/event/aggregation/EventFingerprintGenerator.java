package com.sunflower.reputationrisk.event.aggregation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

final class EventFingerprintGenerator {
    String generate(String aggregationKey, List<Long> contentIds) {
        String input = aggregationKey + "|" + contentIds.stream().sorted().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte value : digest) result.append(String.format("%02x", value));
            return result.toString();
        } catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
