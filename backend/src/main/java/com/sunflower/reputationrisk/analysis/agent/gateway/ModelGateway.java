package com.sunflower.reputationrisk.analysis.agent.gateway;

/** Provider-neutral boundary. No concrete network implementation belongs in this module. */
public interface ModelGateway {
    ModelResponse invoke(ModelRequest request);
}
