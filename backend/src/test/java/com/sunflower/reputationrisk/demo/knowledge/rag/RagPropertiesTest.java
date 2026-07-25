package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RagPropertiesTest {
    @Test
    void candidateTopKUsesMultiplierWhenAboveMinimum() {
        RagProperties properties = new RagProperties();
        properties.setFinalTopK(5);
        properties.setCandidateMultiplier(3);
        properties.setMinimumCandidateTopK(12);

        assertThat(properties.candidateTopK()).isEqualTo(15);
    }

    @Test
    void candidateTopKUsesMinimumWhenMultiplierResultIsSmaller() {
        RagProperties properties = new RagProperties();
        properties.setFinalTopK(2);
        properties.setCandidateMultiplier(3);
        properties.setMinimumCandidateTopK(12);

        assertThat(properties.candidateTopK()).isEqualTo(12);
    }
}
