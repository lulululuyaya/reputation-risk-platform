package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record EventRiskAssessmentSummaryResponse(String assessmentId, String eventId, String assessmentKey,
                                                 Integer assessmentVersion, String ruleVersion, String assessmentTime,
                                                 String status, CurrentRiskAssessmentResponse currentRisk,
                                                 PotentialRiskAssessmentResponse potentialRisk,
                                                 TrendAssessmentResponse trend, BigDecimal confidence,
                                                 RiskDataCompletenessResponse dataCompleteness) { }
