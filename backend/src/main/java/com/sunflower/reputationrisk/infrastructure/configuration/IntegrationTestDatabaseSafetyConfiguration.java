package com.sunflower.reputationrisk.infrastructure.configuration;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/** Prevents opt-in integration tests from ever migrating the local development schema. */
@Configuration
@Profile("db-it")
public class IntegrationTestDatabaseSafetyConfiguration {
    static final String TEST_DATABASE = "reputation_risk_it";

    @Bean
    FlywayMigrationStrategy integrationTestFlywayMigrationStrategy(Environment environment) {
        return flyway -> {
            DatabaseTarget target = DatabaseTarget.parse(environment.getRequiredProperty("spring.datasource.url"));
            if (!TEST_DATABASE.equals(target.database())) {
                throw new IllegalStateException("Refusing database integration test: database must be " + TEST_DATABASE);
            }
            if (!target.isLocalHost()) {
                throw new IllegalStateException("Refusing database integration test: host must be localhost or 127.0.0.1");
            }
            if (environment.getRequiredProperty("spring.datasource.username").equalsIgnoreCase("root")) {
                throw new IllegalStateException("Refusing database integration test: application connection must not use root");
            }
            flyway.migrate();
        };
    }

    private record DatabaseTarget(String host, String database) {
        private static DatabaseTarget parse(String jdbcUrl) {
            String prefix = "jdbc:mysql://";
            if (!jdbcUrl.startsWith(prefix)) {
                throw new IllegalStateException("Refusing database integration test: expected a MySQL JDBC URL");
            }
            String remainder = jdbcUrl.substring(prefix.length());
            int slashIndex = remainder.indexOf('/');
            if (slashIndex < 1 || slashIndex == remainder.length() - 1) {
                throw new IllegalStateException("Refusing database integration test: JDBC URL must include host and database");
            }
            return new DatabaseTarget(remainder.substring(0, slashIndex), remainder.substring(slashIndex + 1).split("\\?", 2)[0]);
        }

        private boolean isLocalHost() {
            return host.equalsIgnoreCase("localhost") || host.equalsIgnoreCase("localhost:3306")
                    || host.equals("127.0.0.1") || host.equals("127.0.0.1:3306");
        }
    }
}
