package com.sunflower.reputationrisk.routing;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;

class RoutingGroundTruthIsolationTest {
    @Test void productionRoutingPackageHasNoGroundTruthTableReference() throws Exception {
        try (var paths = Files.walk(Path.of("src/main/java/com/sunflower/reputationrisk/routing"))) {
            String source = paths.filter(path -> path.toString().endsWith(".java"))
                    .map(path -> { try { return Files.readString(path); } catch (Exception exception) { throw new IllegalStateException(exception); } })
                    .reduce("", String::concat).toLowerCase();
            assertThat(source).doesNotContain("mock_ground_truth", "groundtruth");
        }
    }
}
