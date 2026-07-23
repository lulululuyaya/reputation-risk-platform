package com.sunflower.reputationrisk.event.risk.evaluation;

/** Fixture/import boundary only. It never contributes to risk scoring or event membership changes. */
public record PrimaryContentGroundTruth(long contentId, String currentRiskLevel, String potentialRiskLevel) { }
