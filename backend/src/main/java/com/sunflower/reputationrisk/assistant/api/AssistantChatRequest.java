package com.sunflower.reputationrisk.assistant.api;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Read-only chat request. resourcePublicId is optional — non-event pages (Dashboard, event list, etc.)
 * send only pageType and question. New fields eventPublicId / workOrderPublicId provide clearer context.
 */
public record AssistantChatRequest(
        @NotNull AssistantPageType pageType,
        @Nullable @Size(max = 128) String resourcePublicId,
        @Nullable @Size(max = 128) String eventPublicId,
        @Nullable @Size(max = 128) String workOrderPublicId,
        @NotNull @Size(max = 2_000) String question
) {
    public AssistantChatRequest {
        // Backward compat: use eventPublicId if resourcePublicId is null
        if (resourcePublicId == null && eventPublicId != null) resourcePublicId = eventPublicId;
        if (resourcePublicId == null) resourcePublicId = "";
    }
}
