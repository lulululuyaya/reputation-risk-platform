package com.sunflower.reputationrisk.analysis.agent;

/** Semantic signals are inputs to a later rule engine, never a final risk level. */
public record SemanticRiskSignals(
        Boolean consumerRightsRisk,
        Boolean legalRisk,
        Boolean regulatoryRisk,
        Boolean dataSecurityRisk,
        Boolean fundSecurityRisk,
        Boolean suspectedFraudRisk,
        Boolean misleadingMarketingRisk,
        Boolean collectionComplianceRisk,
        Double evidenceReliability
) {
}
