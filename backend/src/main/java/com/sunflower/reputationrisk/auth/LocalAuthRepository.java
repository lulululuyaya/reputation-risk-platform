package com.sunflower.reputationrisk.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
@Profile("local")
public class LocalAuthRepository {
    private final JdbcTemplate jdbc;

    public LocalAuthRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public LocalUser findByLoginName(String loginName) { return findOne("login_name", loginName); }
    public LocalUser findByUserId(String userId) { return findOne("user_id", userId); }

    public List<DemoAccount> demoAccounts() {
        return jdbc.query("""
                SELECT account.login_name, account.display_name, account.primary_department_code,
                       department.department_name, GROUP_CONCAT(role.role_code ORDER BY role.role_code SEPARATOR ',') role_codes
                FROM local_user_account account
                LEFT JOIN demo_department department ON department.department_code = account.primary_department_code
                LEFT JOIN local_user_role role ON role.user_id = account.user_id
                WHERE account.enabled = 1
                GROUP BY account.user_id, account.login_name, account.display_name, account.primary_department_code, department.department_name
                ORDER BY account.primary_department_code IS NULL, account.primary_department_code, account.login_name
                """, (row, index) -> new DemoAccount(row.getString("login_name"), row.getString("display_name"),
                row.getString("primary_department_code"), row.getString("department_name"), split(row.getString("role_codes"))));
    }

    private LocalUser findOne(String field, String value) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT account.user_id, account.login_name, account.password_algorithm, account.password_salt, account.password_hash,
                       account.display_name, account.primary_department_code, department.department_name, account.data_scope_code, account.enabled
                FROM local_user_account account
                LEFT JOIN demo_department department ON department.department_code = account.primary_department_code
                WHERE account.%s = ?
                """.formatted(field), value);
        if (rows.isEmpty()) return null;
        Map<String, Object> row = rows.getFirst();
        String userId = text(row, "user_id");
        return new LocalUser(userId, text(row, "login_name"), text(row, "password_algorithm"), text(row, "password_salt"),
                text(row, "password_hash"), text(row, "display_name"), text(row, "primary_department_code"), text(row, "department_name"),
                text(row, "data_scope_code"), number(row, "enabled") != 0, roleCodes(userId), departmentCodes(userId));
    }

    private List<String> roleCodes(String userId) { return jdbc.queryForList("SELECT role_code FROM local_user_role WHERE user_id = ? ORDER BY role_code", String.class, userId); }
    private List<String> departmentCodes(String userId) { return jdbc.queryForList("SELECT department_code FROM local_user_scope_department WHERE user_id = ? ORDER BY department_code", String.class, userId); }
    private static String text(Map<String, Object> row, String key) { Object value = row.get(key); return value == null ? null : String.valueOf(value); }
    private static int number(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value instanceof Boolean enabled) return enabled ? 1 : 0;
        if (value instanceof Number number) return number.intValue();
        return Integer.parseInt(String.valueOf(value));
    }
    private static List<String> split(String value) { return value == null || value.isBlank() ? List.of() : List.of(value.split(",")); }

    public record DemoAccount(String loginName, String displayName, String departmentCode, String departmentName, List<String> roleCodes) { }
}
