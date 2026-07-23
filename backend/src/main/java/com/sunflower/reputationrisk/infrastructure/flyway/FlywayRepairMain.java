package com.sunflower.reputationrisk.infrastructure.flyway;

import org.flywaydb.core.Flyway;

/**
 * Small opt-in maintenance entry point for a failed local Flyway migration.
 * It is intentionally not a Spring bean, so it can run before application
 * auto-migration and only receives its credentials from process environment.
 */
public final class FlywayRepairMain {
    private FlywayRepairMain() { }

    public static void main(String[] args) {
        String url = required("MOCK_DB_URL");
        String username = required("MOCK_DB_USERNAME");
        String password = required("MOCK_DB_PASSWORD");
        Flyway.configure()
                .dataSource(url, username, password)
                .locations("classpath:db/migration", "classpath:db/mock-migration")
                .load()
                .repair();
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required for Flyway repair");
        }
        return value;
    }
}
