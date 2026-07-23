package com.sunflower.reputationrisk.event.aggregation;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class EventAggregationGroundTruthIsolationTest {
    @Test
    void productionAggregationDoesNotReferenceGroundTruthTables() throws Exception {
        Path root = Path.of("src/main/java/com/sunflower/reputationrisk/event/aggregation");
        String productionText = Files.walk(root)
                .filter(path -> path.toString().endsWith(".java"))
                .filter(path -> !path.getFileName().toString().contains("Evaluation"))
                .map(path -> {
                    try { return Files.readString(path); } catch (Exception exception) { throw new RuntimeException(exception); }
                })
                .reduce("", (left, right) -> left + "\n" + right);

        assertThat(productionText).doesNotContain("mock_ground_truth", "simulation_ground_truth", "ground_truth_event_code");
    }
}
