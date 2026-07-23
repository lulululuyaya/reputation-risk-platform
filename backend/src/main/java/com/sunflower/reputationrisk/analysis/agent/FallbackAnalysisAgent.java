package com.sunflower.reputationrisk.analysis.agent;

import java.util.List;
import java.util.Objects;

/** Safe local result for unavailable models or rejected provider output. It intentionally makes no semantic claim. */
public class FallbackAnalysisAgent implements AnalysisAgent {
    public static final String MODEL_NAME = "FALLBACK";
    public static final String PROMPT_VERSION = AnalysisAgentContract.PROMPT_VERSION;
    public static final String ANALYSIS_VERSION = AnalysisAgentContract.ANALYSIS_VERSION;

    private final AgentOutputValidator validator;
    private final String reason;

    public FallbackAnalysisAgent(AgentOutputValidator validator) {
        this(validator, "模型不可用或输出不符合契约，已降级为人工复核。");
    }

    public FallbackAnalysisAgent(AgentOutputValidator validator, String reason) {
        this.validator = Objects.requireNonNull(validator, "validator");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("fallback reason must not be blank");
        }
        this.reason = reason;
    }

    @Override
    public AnalysisAgentResult analyze(AnalysisAgentRequest request) {
        AnalysisAgentResult result = new AnalysisAgentResult(
                false,
                AgentContentType.UNKNOWN.name(),
                AgentSentiment.UNKNOWN.name(),
                null,
                null,
                List.of(),
                new SemanticRiskSignals(false, false, false, false, false, false, false, false, 0.0d),
                false,
                false,
                false,
                true,
                0.0d,
                List.of(),
                MODEL_NAME,
                "none",
                PROMPT_VERSION,
                ANALYSIS_VERSION,
                reason,
                null,
                1,
                0L);
        return validator.validateOrThrow(request, result);
    }
}
