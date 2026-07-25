package com.sunflower.reputationrisk.auth;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;

/** Authentication whose principal is the database-backed LocalUser. */
public final class LocalUserAuthenticationToken extends AbstractAuthenticationToken {
    private final LocalUser principal;
    private final Jwt jwt;

    public LocalUserAuthenticationToken(LocalUser principal, Jwt jwt, Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.principal = principal;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override public LocalUser getPrincipal() { return principal; }
    @Override public Jwt getCredentials() { return jwt; }
    @Override public String getName() { return principal.loginName(); }
}
