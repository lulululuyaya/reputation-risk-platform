package com.sunflower.reputationrisk.auth;

import java.util.List;

public record LocalUser(
        String userId,
        String loginName,
        String passwordAlgorithm,
        String passwordSalt,
        String passwordHash,
        String displayName,
        String primaryDepartmentCode,
        String primaryDepartmentName,
        String dataScopeCode,
        boolean enabled,
        List<String> roleCodes,
        List<String> departmentCodes
) {
    public boolean globalScope() { return "GLOBAL".equals(dataScopeCode); }
    public boolean hasRole(String roleCode) { return roleCodes.contains(roleCode); }
}
