package com.sunflower.reputationrisk.analysis.agent.gateway;

/** Raw provider response metadata for a future adapter; callers must still parse and validate it locally. */
public record ModelResponse(
        String content,
        String modelName,
        String modelVersion,
        String providerRequestId
) {
}
