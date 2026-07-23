package com.sunflower.reputationrisk.analysis.agent;

/** A traceable quote from the title, content body, or caller-provided comment summary. */
public record AgentEvidence(
        String evidenceType,
        String sourceType,
        String quote,
        String reason
) {
}
