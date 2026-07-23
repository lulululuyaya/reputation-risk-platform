package com.sunflower.reputationrisk.event.aggregation;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EventAggregationEvaluationServiceTest {
    @Test
    void calculatesPairwiseMetricsAndIssueBreakdown() {
        Map<String, String> truth = Map.of(
                "A", "T1", "B", "T1", "C", "T2", "D", "T2", "E", "T3");
        Map<String, String> predicted = Map.of(
                "A", "P1", "B", "P1", "C", "P1", "D", "P2", "E", "P3");
        Map<String, String> issues = Map.of(
                "A", "ISSUE_01", "B", "ISSUE_01", "C", "ISSUE_01", "D", "ISSUE_01", "E", "ISSUE_02");

        EventAggregationEvaluationMetrics metrics = new EventAggregationEvaluationService().evaluate(predicted, truth, issues);

        assertThat(metrics.pairwisePrecision()).isEqualTo(0.333333);
        assertThat(metrics.pairwiseRecall()).isEqualTo(0.5);
        assertThat(metrics.pairwiseF1()).isEqualTo(0.4);
        assertThat(metrics.falseMergeCount()).isEqualTo(2);
        assertThat(metrics.missedMergeCount()).isEqualTo(1);
        assertThat(metrics.eventSizeDistribution()).containsEntry(3, 1L).containsEntry(1, 2L);
        assertThat(metrics.byIssueCode()).containsKey("ISSUE_01");
    }
}
