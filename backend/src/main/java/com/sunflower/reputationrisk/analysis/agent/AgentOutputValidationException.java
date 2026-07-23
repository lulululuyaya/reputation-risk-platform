package com.sunflower.reputationrisk.analysis.agent;

import java.util.List;

/** Raised when a provider or fixture returns a non-contractual analysis result. */
public class AgentOutputValidationException extends IllegalArgumentException {
    private final List<AgentValidationError> errors;

    public AgentOutputValidationException(List<AgentValidationError> errors) {
        super("Analysis Agent output validation failed: " + errors);
        this.errors = List.copyOf(errors);
    }

    public List<AgentValidationError> getErrors() {
        return errors;
    }
}
