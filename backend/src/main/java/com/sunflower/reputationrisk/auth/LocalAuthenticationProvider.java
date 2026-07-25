package com.sunflower.reputationrisk.auth;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Authenticates the existing PBKDF2_SHA256 local accounts without changing their stored hashes. */
public final class LocalAuthenticationProvider implements AuthenticationProvider {
    private final LocalAuthRepository users;
    private final LocalPasswordHasher passwords = new LocalPasswordHasher();

    public LocalAuthenticationProvider(LocalAuthRepository users) { this.users = users; }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String loginName = authentication.getName() == null ? "" : authentication.getName().trim();
        String password = authentication.getCredentials() == null ? "" : authentication.getCredentials().toString();
        LocalUser user = users.findByLoginName(loginName);
        if (user == null || !passwords.matches(password, user)) throw new BadCredentialsException("Invalid credentials");
        if (!user.enabled()) throw new DisabledException("Account disabled");
        return UsernamePasswordAuthenticationToken.authenticated(user, null,
                user.roleCodes().stream().filter(LocalJwtAuthenticationConverter::knownRole)
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }

    @Override public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
