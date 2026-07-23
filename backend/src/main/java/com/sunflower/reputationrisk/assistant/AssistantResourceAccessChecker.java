package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.AssistantPageType;
import com.sunflower.reputationrisk.auth.LocalUser;

/**
 * Boundary for the platform's future authenticated resource authorization.
 * The assistant invokes it before reading every contextual resource.
 */
@FunctionalInterface
public interface AssistantResourceAccessChecker {
    void verifyReadable(AssistantPageType pageType, String resourcePublicId, LocalUser user);
}
