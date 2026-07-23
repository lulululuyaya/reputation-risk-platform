package com.sunflower.reputationrisk.analysis.agent;

/**
 * Safe, provider-neutral categories for an Agent invocation failure. Values intentionally exclude
 * source text, credentials, and raw provider responses.
 */
public enum AgentExecutionFailureType {
    AGENT_DISABLED,
    CONFIGURATION_ERROR,
    NETWORK_TIMEOUT,
    NETWORK_ERROR,
    MODEL_HTTP_ERROR,
    EMPTY_RESPONSE,
    RESPONSE_TOO_LARGE,
    INVALID_JSON,
    SCHEMA_VALIDATION_FAILED,
    BUSINESS_VALIDATION_FAILED,
    FALLBACK_USED
}
