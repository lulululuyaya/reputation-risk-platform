package com.sunflower.reputationrisk.event.aggregation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoManifestReaderTest {
    @TempDir
    Path temporaryDirectory;

    private final DemoManifestReader reader = new DemoManifestReader();

    @Test
    void readsOnlyContentIdsAndKeepsTheirFrozenOrder() throws IOException {
        Path manifest = temporaryDirectory.resolve("demo.csv");
        Files.writeString(manifest, "content_id,business_category,risk_level\n601,INTEREST_FEE,MEDIUM\n603,COLLECTION_METHOD,LOW\n");

        DemoManifestReader.DemoManifest result = reader.read(manifest.toString());

        assertThat(result.contentIds()).containsExactly(601L, 603L);
        assertThat(result.sha256()).hasSize(64);
    }

    @Test
    void rejectsDuplicateOrMalformedIdsBeforeAnyDatabaseAccess() throws IOException {
        Path duplicate = temporaryDirectory.resolve("duplicate.csv");
        Files.writeString(duplicate, "content_id\n601\n601\n");
        Path malformed = temporaryDirectory.resolve("malformed.csv");
        Files.writeString(malformed, "content_id\nnot-a-number\n");

        assertThatThrownBy(() -> reader.read(duplicate.toString())).hasMessageContaining("duplicate or invalid content_id");
        assertThatThrownBy(() -> reader.read(malformed.toString())).hasMessageContaining("invalid content_id");
    }

    @Test
    void rejectsMissingManifestWithClearFailure() {
        assertThatThrownBy(() -> reader.read(temporaryDirectory.resolve("missing.csv").toString()))
                .hasMessageContaining("demo manifest does not exist");
    }
}
