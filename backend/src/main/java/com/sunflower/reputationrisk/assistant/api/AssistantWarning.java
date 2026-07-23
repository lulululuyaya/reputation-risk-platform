package com.sunflower.reputationrisk.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** A machine-readable limitation or safety notice for the displayed answer. */
public record AssistantWarning(
        @NotNull AssistantWarningCode code,
        @NotNull AssistantWarningLevel level,
        @NotBlank String message
) { }
