package com.sunflower.reputationrisk.analysis.agent;

import java.util.Objects;

/** A compact failure description safe to retain in an in-memory execution trace or a log summary. */
public record AgentExecutionFailure(
        AgentExecutionFailureType type,
        String message
) {
    public AgentExecutionFailure {
        type = Objects.requireNonNull(type, "type");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
    }
}
