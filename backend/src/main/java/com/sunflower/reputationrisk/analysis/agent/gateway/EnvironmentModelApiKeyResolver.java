package com.sunflower.reputationrisk.analysis.agent.gateway;

/** Production resolver. Tests should inject a deterministic resolver instead of mutating process environment. */
public class EnvironmentModelApiKeyResolver implements ModelApiKeyResolver {

    @Override
    public String resolve(String environmentVariableName) {
        return System.getenv(environmentVariableName);
    }
}
