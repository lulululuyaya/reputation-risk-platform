package com.sunflower.reputationrisk.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Frozen request contract for the MVP chat boundary. */
public record AssistantChatRequest(
        @NotNull AssistantPageType pageType,
        @NotBlank @Size(max = 128) String resourcePublicId,
        @NotBlank @Size(max = 2_000) String question
) { }
