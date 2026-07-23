package com.sunflower.reputationrisk.analysis.agent.gateway;

/** A future adapter may map this request to a provider-specific request without exposing provider credentials here. */
public record ModelRequest(
        String systemInstruction,
        String userPayload,
        String promptVersion,
        String traceId
) {
}
