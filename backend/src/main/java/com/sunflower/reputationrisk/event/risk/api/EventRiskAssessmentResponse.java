package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;
import java.util.List;

/** Flat response matching the OpenAPI allOf(EventRiskAssessment, RiskAssessmentSummary) schema. */
public record EventRiskAssessmentResponse(String assessmentId, String eventId, String assessmentKey,
                                          Integer assessmentVersion, String ruleVersion, String assessmentTime,
                                          String status, CurrentRiskAssessmentResponse currentRisk,
                                          PotentialRiskAssessmentResponse potentialRisk,
                                          TrendAssessmentResponse trend, BigDecimal confidence,
                                          RiskDataCompletenessResponse dataCompleteness, String inputFingerprint,
                                          String analysisSource,
                                          List<RiskFactorContributionResponse> factorContributions,
                                          List<RiskEvidenceResponse> evidence) {
    public EventRiskAssessmentResponse {
        factorContributions = List.copyOf(factorContributions == null ? List.of() : factorContributions);
        evidence = List.copyOf(evidence == null ? List.of() : evidence);
    }
}
