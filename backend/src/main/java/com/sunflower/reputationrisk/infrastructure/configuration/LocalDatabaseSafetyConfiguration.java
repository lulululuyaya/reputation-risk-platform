package com.sunflower.reputationrisk.infrastructure.configuration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration
@Profile("local")
public class LocalDatabaseSafetyConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalDatabaseSafetyConfiguration.class);
    private static final String EXPECTED_DATABASE = "reputation_risk_dev";

    @Bean
    FlywayMigrationStrategy localFlywayMigrationStrategy(Environment environment) {
        return flyway -> {
            DatabaseTarget target = DatabaseTarget.parse(environment.getRequiredProperty("spring.datasource.url"));
            String username = environment.getRequiredProperty("spring.datasource.username");
            String password = environment.getProperty("spring.datasource.password");

            if (!EXPECTED_DATABASE.equals(target.database())) {
                throw new IllegalStateException("Refusing Flyway migration: database must be " + EXPECTED_DATABASE);
            }
            if (!target.isLocalHost()) {
                throw new IllegalStateException("Refusing Flyway migration: host must be localhost or 127.0.0.1");
            }
            if ("root".equalsIgnoreCase(username)) {
                throw new IllegalStateException("Refusing Flyway migration: root must not be used");
            }
            if (password == null || password.isBlank()) {
                throw new IllegalStateException("Refusing Flyway migration: DB_PASSWORD must be provided");
            }

            LOGGER.info("Flyway migration target host={}, database={}", target.host(), target.database());
            flyway.migrate();
        };
    }

    private record DatabaseTarget(String host, String database) {
        private static DatabaseTarget parse(String jdbcUrl) {
            String prefix = "jdbc:mysql://";
            if (!jdbcUrl.startsWith(prefix)) {
                throw new IllegalStateException("Refusing Flyway migration: expected a MySQL JDBC URL");
            }

            String remainder = jdbcUrl.substring(prefix.length());
            int slashIndex = remainder.indexOf('/');
            if (slashIndex < 1 || slashIndex == remainder.length() - 1) {
                throw new IllegalStateException("Refusing Flyway migration: JDBC URL must include host and database");
            }

            String host = remainder.substring(0, slashIndex);
            String database = remainder.substring(slashIndex + 1).split("\\?", 2)[0];
            return new DatabaseTarget(host, database);
        }

        private boolean isLocalHost() {
            return host.equalsIgnoreCase("localhost")
                    || host.equalsIgnoreCase("localhost:3306")
                    || host.equals("127.0.0.1")
                    || host.equals("127.0.0.1:3306");
        }
    }
}
