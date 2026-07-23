package com.sunflower.reputationrisk.event.risk.model;

public final class RiskAssessmentTypes {
    private RiskAssessmentTypes() { }
    public enum RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }
    public enum TrendDirection { DECLINING, STABLE, SLOWLY_RISING, RAPIDLY_RISING, SECONDARY_OUTBREAK, INSUFFICIENT_DATA }
    public enum AnalysisSource { LLM_SUCCESS, RULE_FALLBACK, MIXED, UNAVAILABLE }
    public enum AssessmentStatus { SUCCESS, PARTIAL, FAILED }
    public enum FactorDimension { CURRENT, POTENTIAL }
    public enum EvidenceType { CONTENT_ANALYSIS, METRIC_SNAPSHOT, PUBLISHER_ACCOUNT, PROPAGATION_RELATION, EVENT_MEMBER }
}
