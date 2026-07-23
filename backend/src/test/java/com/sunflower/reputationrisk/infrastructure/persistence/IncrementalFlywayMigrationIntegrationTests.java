package com.sunflower.reputationrisk.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("database")
@EnabledIfEnvironmentVariable(named = "RUN_DATABASE_INTEGRATION_TESTS", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_IT_INCREMENTAL_URL", matches = ".*reputation_risk_it_incremental.*")
class IncrementalFlywayMigrationIntegrationTests {

    @Test
    void upgradesAnExistingV4SchemaToTheCurrentMockLocalSchema() {
        String url = System.getenv("DB_IT_INCREMENTAL_URL");
        String username = System.getenv("DB_IT_USERNAME");
        String password = System.getenv("DB_IT_PASSWORD");
        assertThat(url).contains("127.0.0.1", "reputation_risk_it_incremental");
        assertThat(username).isNotBlank();

        Flyway v4 = Flyway.configure().dataSource(url, username, password)
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("4"))
                .load();
        assertThat(v4.migrate().targetSchemaVersion).isEqualTo("4");

        Flyway current = Flyway.configure().dataSource(url, username, password)
                .locations("classpath:db/migration", "classpath:db/mock-migration")
                .load();
        assertThat(current.migrate().targetSchemaVersion).isEqualTo("9021");
        assertThat(current.info().current().getVersion().getVersion()).isEqualTo("9021");
    }
}
