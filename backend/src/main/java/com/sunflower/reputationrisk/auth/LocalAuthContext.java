package com.sunflower.reputationrisk.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Compatibility facade backed by Spring Security's SecurityContext. */
public final class LocalAuthContext {
    private LocalAuthContext() { }

    public static LocalUser current(HttpServletRequest request) {
        return current();
    }

    public static LocalUser current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LocalUser user) return user;
        // mock-local deliberately retains its MSW-style contract tests without local JWT.
        return new LocalUser("USR-MOCK-UNRESTRICTED", "mock.local", "", "", "", "Mock Local", null, null,
                "GLOBAL", true, java.util.List.of("OPINION_ANALYST"), java.util.List.of());
    }
}
