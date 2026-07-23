package com.sunflower.reputationrisk.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** A concise, public-id based source reference for a chat answer. */
public record AssistantReference(
        @NotNull AssistantReferenceType referenceType,
        @NotBlank String resourcePublicId,
        @NotBlank String title,
        String summary
) { }
