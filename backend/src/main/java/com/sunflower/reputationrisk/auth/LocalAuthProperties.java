package com.sunflower.reputationrisk.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import jakarta.annotation.PostConstruct;

import java.time.Duration;

/** Local-only signing configuration. A production identity provider is intentionally out of scope. */
@ConfigurationProperties(prefix = "local-auth")
public class LocalAuthProperties {
    private String jwtSecret;
    private Duration tokenTtl = Duration.ofHours(8);
    private String jwtIssuer = "reputation-risk-platform-local";
    private String jwtAudience = "reputation-risk-platform-api";

    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    public Duration getTokenTtl() { return tokenTtl; }
    public void setTokenTtl(Duration tokenTtl) { this.tokenTtl = tokenTtl; }
    public String getJwtIssuer() { return jwtIssuer; }
    public void setJwtIssuer(String jwtIssuer) { this.jwtIssuer = jwtIssuer; }
    public String getJwtAudience() { return jwtAudience; }
    public void setJwtAudience(String jwtAudience) { this.jwtAudience = jwtAudience; }

    @PostConstruct
    void validate() {
        if (jwtSecret == null || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("local-auth.jwt-secret must contain at least 32 bytes");
        }
        if (jwtIssuer == null || jwtIssuer.isBlank() || jwtAudience == null || jwtAudience.isBlank()) {
            throw new IllegalStateException("local-auth.jwt-issuer and local-auth.jwt-audience are required");
        }
    }
}
