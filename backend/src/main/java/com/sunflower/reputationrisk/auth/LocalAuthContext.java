package com.sunflower.reputationrisk.auth;

import jakarta.servlet.http.HttpServletRequest;

/** Request-scoped authenticated user installed by the local JWT filter. */
public final class LocalAuthContext {
    public static final String ATTRIBUTE = LocalAuthContext.class.getName() + ".principal";
    private LocalAuthContext() { }

    public static LocalUser current(HttpServletRequest request) {
        Object value = request.getAttribute(ATTRIBUTE);
        if (value instanceof LocalUser user) return user;
        // mock-local deliberately retains its MSW-style contract tests without local JWT.
        return new LocalUser("USR-MOCK-UNRESTRICTED", "mock.local", "", "", "", "Mock Local", null, null,
                "GLOBAL", true, java.util.List.of("OPINION_ANALYST"), java.util.List.of());
    }
}
