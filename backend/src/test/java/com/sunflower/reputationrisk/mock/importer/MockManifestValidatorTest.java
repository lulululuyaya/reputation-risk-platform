package com.sunflower.reputationrisk.mock.importer;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class MockManifestValidatorTest {

    @Test
    void validatesTheFrozenV3ManifestAndCrossFileBusinessKeys() {
        ValidatedMockData data = new MockManifestValidator().validate(Path.of("..", "data", "mock"));

        assertThat(data.batchCode()).isEqualTo(MockManifestValidator.DATA_VERSION);
        assertThat(data.rows("source_account.csv")).hasSize(180);
        assertThat(data.rows("raw_public_opinion.csv")).hasSize(600);
        assertThat(data.rows("public_opinion_comment.csv")).hasSize(1800);
        assertThat(data.rows("metric_snapshot.csv")).hasSize(2385);
        assertThat(data.rows("public_opinion_event.csv")).hasSize(24);
        assertThat(data.rows("event_content_relation.csv")).hasSize(385);
        assertThat(data.rows("content_propagation_relation.csv")).hasSize(361);
        assertThat(data.rows("simulation_ground_truth.csv")).hasSize(600);
    }
}
