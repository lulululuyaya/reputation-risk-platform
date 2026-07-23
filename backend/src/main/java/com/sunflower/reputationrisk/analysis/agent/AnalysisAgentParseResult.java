package com.sunflower.reputationrisk.analysis.agent;

import java.util.Objects;

/** Result of locally parsing and validating a model response without exposing raw response text. */
public record AnalysisAgentParseResult(
        AnalysisAgentResult result,
        AgentExecutionFailure failure
) {
    public AnalysisAgentParseResult {
        if ((result == null) == (failure == null)) {
            throw new IllegalArgumentException("exactly one of result or failure must be present");
        }
    }

    public static AnalysisAgentParseResult success(AnalysisAgentResult result) {
        return new AnalysisAgentParseResult(Objects.requireNonNull(result, "result"), null);
    }

    public static AnalysisAgentParseResult failure(AgentExecutionFailureType type, String message) {
        return new AnalysisAgentParseResult(null, new AgentExecutionFailure(type, message));
    }

    public boolean isSuccess() {
        return result != null;
    }
}
