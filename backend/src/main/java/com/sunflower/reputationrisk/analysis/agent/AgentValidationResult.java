package com.sunflower.reputationrisk.analysis.agent;

import java.util.List;

public record AgentValidationResult(List<AgentValidationError> errors) {
    public AgentValidationResult {
        errors = List.copyOf(errors);
    }

    public boolean isValid() {
        return errors.isEmpty();
    }
}
