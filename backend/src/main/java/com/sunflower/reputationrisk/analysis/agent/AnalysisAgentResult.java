package com.sunflower.reputationrisk.analysis.agent;

import java.util.List;

/** Structured semantic output only. It contains neither final routing nor workflow decisions. */
public record AnalysisAgentResult(
        Boolean relevant,
        String contentType,
        String sentiment,
        String coreAppeal,
        String businessCategoryCandidate,
        List<String> issueCodeCandidates,
        SemanticRiskSignals semanticRiskSignals,
        Boolean mediaInvolved,
        Boolean regulatoryInvolved,
        Boolean officialResponse,
        Boolean manualReviewSuggested,
        Double confidence,
        List<AgentEvidence> evidence,
        String modelName,
        String modelVersion,
        String promptVersion,
        String analysisVersion,
        String fallbackReason,
        String rawModelOutput,
        int attemptCount,
        long durationMs
) {

    /** Runtime audit fields are injected locally and are never accepted from provider JSON. */
    public AnalysisAgentResult withExecutionMetadata(String rawOutput, int attempts, long elapsedMs) {
        return new AnalysisAgentResult(relevant, contentType, sentiment, coreAppeal, businessCategoryCandidate,
                issueCodeCandidates, semanticRiskSignals, mediaInvolved, regulatoryInvolved, officialResponse,
                manualReviewSuggested, confidence, evidence, modelName, modelVersion, promptVersion, analysisVersion,
                fallbackReason, rawOutput, attempts, elapsedMs);
    }

    /** Provider response metadata is authoritative; model-produced identity fields are not. */
    public AnalysisAgentResult withProviderModelMetadata(String providerModelName, String providerModelVersion) {
        return new AnalysisAgentResult(relevant, contentType, sentiment, coreAppeal, businessCategoryCandidate,
                issueCodeCandidates, semanticRiskSignals, mediaInvolved, regulatoryInvolved, officialResponse,
                manualReviewSuggested, confidence, evidence,
                providerModelName == null || providerModelName.isBlank() ? modelName : providerModelName,
                providerModelVersion == null || providerModelVersion.isBlank() ? modelVersion : providerModelVersion,
                promptVersion, analysisVersion, fallbackReason, rawModelOutput, attemptCount, durationMs);
    }
}
