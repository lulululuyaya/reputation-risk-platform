package com.sunflower.reputationrisk.analysis.evaluation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RelevanceConfusionMatrixTest {

    @Test
    void calculatesTpFpTnFnWithRelevantTrueAsThePositiveClass() {
        RelevanceConfusionMatrix matrix = RelevanceConfusionMatrix.fromRows(List.of(
                Map.of("prediction", "RELEVANT", "truth", true),
                Map.of("prediction", "RELEVANT", "truth", false),
                Map.of("prediction", "IRRELEVANT", "truth", false),
                Map.of("prediction", "IRRELEVANT", "truth", true)), "prediction", "truth");

        assertThat(matrix.truePositive()).isEqualTo(1);
        assertThat(matrix.falsePositive()).isEqualTo(1);
        assertThat(matrix.trueNegative()).isEqualTo(1);
        assertThat(matrix.falseNegative()).isEqualTo(1);
        assertThat(matrix.accuracy()).isEqualTo(0.5d);
        assertThat(matrix.precision()).isEqualTo(0.5d);
        assertThat(matrix.recall()).isEqualTo(0.5d);
        assertThat(matrix.f1()).isEqualTo(0.5d);
    }

    @Test
    void acceptsJdbcBooleanAndTinyintRepresentationsWithoutChangingTheirMeaning() {
        assertThat(RelevanceConfusionMatrix.decode(Boolean.TRUE, "truth")).isTrue();
        assertThat(RelevanceConfusionMatrix.decode(1, "truth")).isTrue();
        assertThat(RelevanceConfusionMatrix.decode(Boolean.FALSE, "truth")).isFalse();
        assertThat(RelevanceConfusionMatrix.decode(0, "truth")).isFalse();
    }

    @Test
    void rejectsNullInsteadOfSilentlyTreatingItAsIrrelevant() {
        assertThatThrownBy(() -> RelevanceConfusionMatrix.decode(null, "truth"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NULL relevance value");
    }
}
