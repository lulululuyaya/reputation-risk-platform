package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.AssistantPageType;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import com.sunflower.reputationrisk.auth.LocalUser;

/** Applies the same server-side event data scope used by the event detail endpoint. */
final class PolicyBackedAssistantResourceAccessChecker implements AssistantResourceAccessChecker {
    private final LocalAuthorizationPolicy access;

    PolicyBackedAssistantResourceAccessChecker(LocalAuthorizationPolicy access) {
        this.access = access;
    }

    @Override
    public void verifyReadable(AssistantPageType pageType, String resourcePublicId, LocalUser user) {
        if (pageType != AssistantPageType.EVENT_DETAIL || user == null || !access.canViewEvent(user, resourcePublicId)) {
            throw new AssistantAccessDeniedException("resource is outside the authenticated user's data scope");
        }
    }
}
