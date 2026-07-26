package com.sunflower.reputationrisk.auth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LocalReportPermissionTest {
    @Test
    void currentUserResponseExposesRealRoleAndScopeStructure() {
        LocalAuthService service = new LocalAuthService(null, null, null) {
            @Override
            public CurrentUserResponse currentUser(LocalUser user) {
                return super.currentUser(user);
            }
        };
        LocalUser user = new LocalUser("USR-LOCAL-SUPERVISOR-001", "management.supervisor", "", "", "", "吴督办", null, null, "GLOBAL", true, List.of("MANAGER"), List.of());

        CurrentUserResponseAssert.assertThat(service.currentUser(user));
    }

    @Test
    void reportPermissionsRequireGlobalScopeForManagementRoles() {
        LocalUser manager = new LocalUser("USR-1", "management.supervisor", "", "", "", "吴督办", null, null, "GLOBAL", true, List.of("MANAGER"), List.of());
        LocalUser adminReadOnly = new LocalUser("USR-2", "system.admin", "", "", "", "系统管理员", null, null, "READ_ONLY", true, List.of("SYSTEM_ADMIN"), List.of());
        LocalUser handler = new LocalUser("USR-3", "credit.handler", "", "", "", "周信审", "CREDIT_RISK", "信用风险管理部", "DEPARTMENT_RELATED", true, List.of("BUSINESS_HANDLER"), List.of("CREDIT_RISK"));

        assertThat(manager.globalScope()).isTrue();
        assertThat(manager.hasRole("MANAGER")).isTrue();
        assertThat(adminReadOnly.globalScope()).isFalse();
        assertThat(adminReadOnly.hasRole("SYSTEM_ADMIN")).isTrue();
        assertThat(handler.globalScope()).isFalse();
    }

    private static final class CurrentUserResponseAssert {
        static void assertThat(LocalAuthService.CurrentUserResponse response) {
            org.assertj.core.api.Assertions.assertThat(response.roles()).extracting(LocalAuthService.RoleResponse::roleCode).containsExactly("MANAGER");
            org.assertj.core.api.Assertions.assertThat(response.dataScope().scopeCode()).isEqualTo("GLOBAL");
            org.assertj.core.api.Assertions.assertThat(response.allowedActions()).isEmpty();
        }
    }
}
