package com.sunflower.reputationrisk.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpringSecurityJwtContractTest {
    private final LocalUser user = new LocalUser("USR-LOCAL-TEST", "test.user", "PBKDF2_SHA256", "", "",
            "测试用户", "OU-TEST", "测试部门", "DEPARTMENT_RELATED", true,
            List.of("OPINION_ANALYST"), List.of("OU-TEST"));

    @Test
    void resourceServerDecoderAcceptsOnlySignedTokensWithExpectedIssuerAndAudience() {
        LocalAuthProperties issuerProperties = properties("issuer-a", "audience-a");
        String token = new LocalJwtService(new ObjectMapper(), issuerProperties).issue(user).accessToken();
        Jwt jwt = new SecurityConfiguration().localJwtDecoder(issuerProperties).decode(token);

        assertThat(jwt.getSubject()).isEqualTo(user.userId());
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("OPINION_ANALYST");
        assertThat(jwt.getAudience()).containsExactly("audience-a");
        assertThat(jwt.getId()).isNotBlank();

        assertThatThrownBy(() -> new SecurityConfiguration().localJwtDecoder(properties("issuer-b", "audience-a")).decode(token))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> new SecurityConfiguration().localJwtDecoder(properties("issuer-a", "audience-b")).decode(token))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> new SecurityConfiguration().localJwtDecoder(issuerProperties).decode(token + "x"))
                .isInstanceOf(JwtException.class);
    }

    private static LocalAuthProperties properties(String issuer, String audience) {
        LocalAuthProperties properties = new LocalAuthProperties();
        properties.setJwtSecret("test-only-security-secret-that-is-long-enough-for-hs256-2026");
        properties.setTokenTtl(Duration.ofMinutes(5)); properties.setJwtIssuer(issuer); properties.setJwtAudience(audience);
        return properties;
    }
}
