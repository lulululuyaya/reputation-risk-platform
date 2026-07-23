package com.sunflower.reputationrisk.event.risk.evaluation;

import java.math.BigDecimal;
import java.util.List;

/** An already-related event and its persisted prediction, supplied only to the independent evaluator. */
public record EventRiskEvaluationCase(String eventId, String predictedCurrentRiskLevel,
                                      String predictedPotentialRiskLevel, BigDecimal confidence,
                                      BigDecimal dataCompleteness, List<PrimaryContentGroundTruth> primaryMembers) {
    public EventRiskEvaluationCase { primaryMembers = List.copyOf(primaryMembers == null ? List.of() : primaryMembers); }
}
