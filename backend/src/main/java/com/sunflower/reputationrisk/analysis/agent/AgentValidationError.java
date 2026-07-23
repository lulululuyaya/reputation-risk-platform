package com.sunflower.reputationrisk.analysis.agent;

/** A machine-readable validation failure. */
public record AgentValidationError(String code, String field, String message) {
}
