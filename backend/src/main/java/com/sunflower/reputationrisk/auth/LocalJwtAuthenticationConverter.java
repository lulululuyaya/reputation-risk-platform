package com.sunflower.reputationrisk.auth;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import java.util.List;

/** Converts a validated JWT into a current user loaded from the database. */
@Component
@Profile("local")
public final class LocalJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final LocalAuthRepository users;

    public LocalJwtAuthenticationConverter(LocalAuthRepository users) { this.users = users; }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        try {
            LocalUser user = users.findByUserId(jwt.getSubject());
            if (user == null || !user.enabled()) throw new BadCredentialsException("Invalid or disabled local user");
            List<SimpleGrantedAuthority> authorities = user.roleCodes().stream()
                    .filter(LocalJwtAuthenticationConverter::knownRole)
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
            return new LocalUserAuthenticationToken(user, jwt, authorities);
        } catch (BadCredentialsException exception) { throw exception;
        } catch (RuntimeException exception) { throw new BadCredentialsException("Unable to load local user", exception); }
    }

    static boolean knownRole(String role) {
        return switch (role) {
            case "OPINION_ANALYST", "RISK_REVIEWER", "BUSINESS_HANDLER", "CONSUMER_PROTECTION",
                 "BRAND_PR", "LEGAL_COMPLIANCE", "MANAGER", "SYSTEM_ADMIN", "TECHNICAL_READONLY" -> true;
            default -> false;
        };
    }
}
