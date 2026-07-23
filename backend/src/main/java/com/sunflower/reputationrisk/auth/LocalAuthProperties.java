package com.sunflower.reputationrisk.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Local-only signing configuration. A production identity provider is intentionally out of scope. */
@ConfigurationProperties(prefix = "local-auth")
public class LocalAuthProperties {
    private String jwtSecret = "sunflower-local-development-only-jwt-secret-change-before-production-2026";
    private Duration tokenTtl = Duration.ofHours(8);

    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    public Duration getTokenTtl() { return tokenTtl; }
    public void setTokenTtl(Duration tokenTtl) { this.tokenTtl = tokenTtl; }
}
