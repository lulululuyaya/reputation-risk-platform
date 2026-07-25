package com.sunflower.reputationrisk.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
@Profile("local")
public class LocalAuthService {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private final LocalAuthRepository users;
    private final AuthenticationManager authenticationManager;
    private final LocalJwtService tokens;

    public LocalAuthService(LocalAuthRepository users, AuthenticationManager authenticationManager, LocalJwtService tokens) {
        this.users = users; this.authenticationManager = authenticationManager; this.tokens = tokens;
    }

    public LoginResult login(String loginName, String password) {
        LocalUser user;
        try {
            user = (LocalUser) authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    loginName == null ? "" : loginName.trim(), password == null ? "" : password)).getPrincipal();
        } catch (org.springframework.security.core.AuthenticationException exception) { throw new AuthenticationException(); }
        LocalJwtService.IssuedToken issued = tokens.issue(user);
        return new LoginResult(issued.accessToken(), TIME.format(issued.expiresAt().atOffset(ZoneOffset.ofHours(8))), currentUser(user));
    }

    public CurrentUserResponse currentUser(LocalUser user) {
        DepartmentResponse department = user.primaryDepartmentCode() == null ? null : new DepartmentResponse(user.primaryDepartmentCode(), user.primaryDepartmentName());
        List<RoleResponse> roles = user.roleCodes().stream().map(role -> new RoleResponse(role, roleName(role), List.of())).toList();
        return new CurrentUserResponse(user.userId(), user.loginName(), user.displayName(), department, user.enabled(), roles, List.of(),
                new DataScopeResponse(user.dataScopeCode(), user.departmentCodes()));
    }

    public List<DemoAccountResponse> demoAccounts() {
        return users.demoAccounts().stream().map(account -> new DemoAccountResponse(account.loginName(), account.displayName(),
                account.departmentCode() == null ? null : new DepartmentResponse(account.departmentCode(), account.departmentName()),
                account.roleCodes().stream().map(LocalAuthService::roleName).toList())).toList();
    }

    private static String roleName(String code) {
        return switch (code) {
            case "OPINION_ANALYST" -> "舆情管理岗";
            case "RISK_REVIEWER" -> "风险复核岗";
            case "CONSUMER_PROTECTION" -> "消费者权益保护授权角色";
            case "BRAND_PR" -> "品牌与公关授权角色";
            case "BUSINESS_HANDLER" -> "职能部门经办岗";
            case "LEGAL_COMPLIANCE" -> "法律合规授权角色";
            case "MANAGER" -> "管理督办岗";
            case "SYSTEM_ADMIN" -> "系统管理员";
            case "TECHNICAL_READONLY" -> "技术只读用户";
            default -> code;
        };
    }

    public record LoginResult(String accessToken, String expiresAt, CurrentUserResponse user) { }
    public record DepartmentResponse(String code, String name) { }
    public record RoleResponse(String roleCode, String name, List<String> permissionCodes) { }
    public record DataScopeResponse(String scopeCode, List<String> departmentCodes) { }
    public record CurrentUserResponse(String userId, String loginName, String displayName, DepartmentResponse department, boolean enabled,
                                      List<RoleResponse> roles, List<Map<String, Object>> allowedActions, DataScopeResponse dataScope) { }
    public record DemoAccountResponse(String loginName, String displayName, DepartmentResponse department, List<String> roleNames) { }
    public static final class AuthenticationException extends RuntimeException { }
}
