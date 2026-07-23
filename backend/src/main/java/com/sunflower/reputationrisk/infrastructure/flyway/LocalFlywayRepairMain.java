package com.sunflower.reputationrisk.infrastructure.flyway;

import org.flywaydb.core.Flyway;

/**
 * Opt-in repair entry point for the real local development database.
 *
 * <p>This is intentionally separate from {@link FlywayRepairMain}: the latter
 * supports the isolated mock-data importer and therefore accepts MOCK_DB_*.
 * Local application recovery must use the same DB_* credentials as the
 * {@code local} Spring profile.</p>
 */
public final class LocalFlywayRepairMain {
    private static final String DEFAULT_LOCAL_URL =
            "jdbc:mysql://localhost:3306/reputation_risk_dev?useUnicode=true&characterEncoding=utf8"
                    + "&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false";

    private LocalFlywayRepairMain() { }

    public static void main(String[] args) {
        Flyway.configure()
                .dataSource(valueOrDefault("DB_URL", DEFAULT_LOCAL_URL), required("DB_USERNAME"), required("DB_PASSWORD"))
                .locations("classpath:db/migration")
                .load()
                .repair();
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required for local Flyway repair");
        }
        return value;
    }

    private static String valueOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
