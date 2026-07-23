package com.sunflower.reputationrisk.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalAuthenticationTest {
    private final LocalUser user = new LocalUser("USR-LOCAL-TEST", "test.user", "PBKDF2_SHA256",
            "c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2", "OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=",
            "测试用户", "OPERATIONS", "运营管理部", "DEPARTMENT_RELATED", true, List.of("BUSINESS_HANDLER"), List.of("OPERATIONS"));

    @Test
    void verifiesSeededPasswordWithoutKeepingPlaintext() {
        LocalPasswordHasher passwords = new LocalPasswordHasher();
        assertThat(passwords.matches("Sunflower2026!", user)).isTrue();
        assertThat(passwords.matches("wrong-password", user)).isFalse();
    }

    @Test
    void issuesSignedExpiringJwtAndRejectsTampering() {
        LocalAuthProperties properties = new LocalAuthProperties(); properties.setTokenTtl(Duration.ofMinutes(5));
        LocalJwtService tokens = new LocalJwtService(new ObjectMapper(), properties);
        String token = tokens.issue(user).accessToken();
        assertThat(tokens.verifyAndGetUserId(token)).isEqualTo("USR-LOCAL-TEST");
        assertThatThrownBy(() -> tokens.verifyAndGetUserId(token + "x")).isInstanceOf(LocalJwtService.TokenException.class);
    }

    @Test
    void mapsMysqlTinyIntOneEnabledFlagReturnedAsBoolean() {
        JdbcTemplate jdbc = new JdbcTemplate() {
            @Override
            public List<Map<String, Object>> queryForList(String sql, Object... args) {
                return List.of(Map.of(
                        "user_id", "USR-LOCAL-TEST", "login_name", "test.user", "password_algorithm", "PBKDF2_SHA256",
                        "password_salt", "c2FsdA==", "password_hash", "aGFzaA==", "display_name", "测试用户",
                        "primary_department_code", "OPERATIONS", "department_name", "运营管理部", "data_scope_code", "DEPARTMENT_RELATED",
                        "enabled", true));
            }

            @Override
            public <T> List<T> queryForList(String sql, Class<T> elementType, Object... args) {
                return List.of();
            }
        };

        assertThat(new LocalAuthRepository(jdbc).findByLoginName("test.user").enabled()).isTrue();
    }
}
