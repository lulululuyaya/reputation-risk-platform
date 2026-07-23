package com.sunflower.reputationrisk.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * A non-executing suggestion. The client must navigate or start a separately
 * authorized user action; it must never treat this as a server-side command.
 */
public record AssistantSuggestedAction(
        @NotNull AssistantSuggestedActionCode actionCode,
        @NotBlank String label,
        String description,
        @NotNull AssistantPageType targetPageType,
        @NotBlank String resourcePublicId,
        boolean requiresHumanConfirmation
) { }
