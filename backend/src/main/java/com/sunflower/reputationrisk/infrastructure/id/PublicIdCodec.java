package com.sunflower.reputationrisk.infrastructure.id;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Encodes the globally unique database id as a readable, API-safe identifier. */
public final class PublicIdCodec {
    private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    // Most public kinds are three letters (EVT/REV/ROU), while the established
    // work-order contract intentionally uses the two-letter WO prefix.
    private static final Pattern PATTERN = Pattern.compile("^([A-Z]{2,4})(?:-([A-Z0-9_]+))?-([0-9A-HJKMNP-TV-Z]{13})$");

    private PublicIdCodec() { }

    public static String encode(String kind, String platformCode, long id) {
        if (id <= 0) throw new IllegalArgumentException("Global id must be positive");
        String normalizedKind = kind.toUpperCase(Locale.ROOT);
        String prefix = platformCode == null || platformCode.isBlank()
                ? normalizedKind : normalizedKind + "-" + platformCode.toUpperCase(Locale.ROOT);
        return prefix + "-" + encodeBase32(id);
    }

    public static long decode(String publicId) {
        Matcher matcher = PATTERN.matcher(publicId == null ? "" : publicId);
        if (!matcher.matches()) throw new IllegalArgumentException("Invalid public identifier");
        String encoded = matcher.group(3);
        long value = 0;
        for (int index = 0; index < encoded.length(); index++) {
            int digit = ALPHABET.indexOf(encoded.charAt(index));
            if (digit < 0) throw new IllegalArgumentException("Invalid public identifier");
            value = (value << 5) | digit;
        }
        if (value <= 0) throw new IllegalArgumentException("Invalid public identifier");
        return value;
    }

    public static String encodeBase32(long id) {
        char[] result = new char[13];
        long value = id;
        for (int index = result.length - 1; index >= 0; index--) {
            result[index] = ALPHABET.charAt((int) (value & 31));
            value >>>= 5;
        }
        if (value != 0) throw new IllegalArgumentException("Global id is outside 63-bit range");
        return new String(result);
    }
}
