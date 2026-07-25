package com.sunflower.reputationrisk.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Method-security bridge: roles and resource scope remain separate checks. */
@Component("localSecurity")
public final class LocalMethodSecurity {
    private final ObjectProvider<LocalAuthorizationPolicy> access;

    public LocalMethodSecurity(ObjectProvider<LocalAuthorizationPolicy> access) { this.access = access; }

    public boolean canReadEvent(Authentication authentication, String eventCode) {
        LocalAuthorizationPolicy policy = access.getIfAvailable();
        if (policy == null) return true; // explicitly limited to the mock-local profile
        LocalUser user = user(authentication);
        return user != null && policy.canViewEvent(user, eventCode);
    }

    public boolean canReadWorkOrder(Authentication authentication, String workOrderId) {
        LocalAuthorizationPolicy policy = access.getIfAvailable();
        if (policy == null) return true;
        LocalUser user = user(authentication);
        return user != null && policy.canViewWorkOrder(user, workOrderId);
    }

    public boolean canActOnEvent(Authentication authentication, String eventCode, String allowedRoles) {
        return canReadEvent(authentication, eventCode) && hasRole(authentication, allowedRoles);
    }

    public boolean canActOnWorkOrder(Authentication authentication, String workOrderId, String allowedRoles) {
        return canReadWorkOrder(authentication, workOrderId) && hasRole(authentication, allowedRoles);
    }

    public boolean canReadGlobalReport(Authentication authentication) {
        if (access.getIfAvailable() == null) return true;
        LocalUser user = user(authentication);
        return user != null && user.globalScope() && (user.hasRole("OPINION_ANALYST") || user.hasRole("RISK_REVIEWER") || user.hasRole("MANAGER") || user.hasRole("SYSTEM_ADMIN"));
    }

    public boolean canManageGlobalReport(Authentication authentication) {
        if (access.getIfAvailable() == null) return true;
        LocalUser user = user(authentication);
        return user != null && user.globalScope() && (user.hasRole("MANAGER") || user.hasRole("SYSTEM_ADMIN"));
    }

    private boolean hasRole(Authentication authentication, String allowedRoles) {
        if (access.getIfAvailable() == null) return true;
        LocalUser user = user(authentication);
        if (user == null) return false;
        for (String role : allowedRoles.split(",")) if (user.hasRole(role)) return true;
        return false;
    }

    private static LocalUser user(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof LocalUser user ? user : null;
    }
}
