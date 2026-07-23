package com.sunflower.reputationrisk.event.risk.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import static com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.*;

public record EventRiskAssessmentResult(
        long eventId, LocalDateTime assessmentTime, String assessmentKey, String ruleVersion, String inputFingerprint,
        AssessmentStatus status, RiskScore currentRisk, RiskScore potentialRisk, Trend trend, BigDecimal confidence,
        Completeness completeness, AnalysisSource analysisSource, List<RiskFactorContribution> factorContributions,
        List<RiskEvidence> evidence, Map<String, Object> featureSnapshot, List<String> degradationReasons
) {
    public record RiskScore(BigDecimal score, RiskLevel level, BigDecimal availableWeight, BigDecimal escalationProbability) { }
    public record Trend(TrendDirection direction, LocalDateTime observedFrom, LocalDateTime observedTo, int snapshotCount,
                        BigDecimal observationWindowHours, BigDecimal growthRate, BigDecimal growthPerHour, BigDecimal acceleration,
                        String insufficientDataReason, boolean counterResetDetected) { }
    public record Completeness(BigDecimal overall, BigDecimal contentAnalysis, BigDecimal metrics, BigDecimal publisherInfluence,
                               BigDecimal propagation, BigDecimal historicalSimilarity) { }
    public record RiskFactorContribution(String factorCode, FactorDimension dimension, BigDecimal configuredWeight, boolean available,
                                         BigDecimal normalizedWeight, BigDecimal rawScore, BigDecimal weightedScore, String source, String reason) { }
    public record RiskEvidence(EvidenceType evidenceType, String referenceType, String referenceId, LocalDateTime observedAt,
                               List<String> factorCodes, String description) {
        public RiskEvidence { factorCodes = List.copyOf(factorCodes == null ? List.of() : factorCodes); }
    }
}
