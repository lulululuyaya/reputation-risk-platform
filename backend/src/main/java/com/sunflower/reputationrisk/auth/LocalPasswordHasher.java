package com.sunflower.reputationrisk.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

final class LocalPasswordHasher {
    private static final int ITERATIONS = 210_000;
    private static final int KEY_LENGTH_BITS = 256;

    boolean matches(String password, LocalUser user) {
        if (!"PBKDF2_SHA256".equals(user.passwordAlgorithm())) return false;
        try {
            byte[] salt = Base64.getDecoder().decode(user.passwordSalt());
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
            byte[] actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            byte[] expected = Base64.getDecoder().decode(user.passwordHash());
            spec.clearPassword();
            return MessageDigest.isEqual(actual, expected);
        } catch (Exception exception) {
            return false;
        }
    }

    static String fingerprint(String value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8)); }
}
