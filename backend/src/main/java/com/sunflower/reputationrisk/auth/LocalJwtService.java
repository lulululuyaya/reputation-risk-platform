package com.sunflower.reputationrisk.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Profile("local")
public class LocalJwtService {
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private final ObjectMapper json;
    private final LocalAuthProperties properties;

    public LocalJwtService(ObjectMapper json, LocalAuthProperties properties) { this.json = json; this.properties = properties; }

    public IssuedToken issue(LocalUser user) {
        try {
            Instant now = Instant.now();
            Instant expiresAt = now.plus(properties.getTokenTtl());
            String header = encode(Map.of("alg", "HS256", "typ", "JWT"));
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("sub", user.userId()); claims.put("login", user.loginName()); claims.put("iat", now.getEpochSecond()); claims.put("exp", expiresAt.getEpochSecond());
            String payload = encode(claims);
            String signed = header + "." + payload;
            return new IssuedToken(signed + "." + sign(signed), expiresAt);
        } catch (Exception exception) { throw new IllegalStateException("无法签发本地访问令牌", exception); }
    }

    public String verifyAndGetUserId(String token) {
        try {
            String[] parts = token == null ? new String[0] : token.split("\\.");
            if (parts.length != 3 || !MessageDigest.isEqual(DECODER.decode(parts[2]), DECODER.decode(sign(parts[0] + "." + parts[1])))) throw new TokenException();
            Map<String, Object> claims = json.readValue(DECODER.decode(parts[1]), new TypeReference<>() { });
            Object exp = claims.get("exp"); Object subject = claims.get("sub");
            if (!(exp instanceof Number expiry) || expiry.longValue() <= Instant.now().getEpochSecond() || !(subject instanceof String userId) || userId.isBlank()) throw new TokenException();
            return userId;
        } catch (TokenException exception) { throw exception;
        } catch (Exception exception) { throw new TokenException(); }
    }

    private String encode(Object value) throws Exception { return ENCODER.encodeToString(json.writeValueAsBytes(value)); }
    private String sign(String input) throws Exception { Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256")); return ENCODER.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8))); }

    public record IssuedToken(String accessToken, Instant expiresAt) { }
    public static final class TokenException extends RuntimeException { }
}
