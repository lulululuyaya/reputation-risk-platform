package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;

/** Makes the optional existing ModelGateway testable without creating a provider-specific assistant client. */
@FunctionalInterface
public interface AssistantModelGatewayProvider {
    ModelGateway getIfAvailable();
}
