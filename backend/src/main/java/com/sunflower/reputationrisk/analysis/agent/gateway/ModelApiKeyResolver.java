package com.sunflower.reputationrisk.analysis.agent.gateway;

/** Resolves a credential by environment-variable name without putting the credential in application properties. */
@FunctionalInterface
public interface ModelApiKeyResolver {

    String resolve(String environmentVariableName);
}
