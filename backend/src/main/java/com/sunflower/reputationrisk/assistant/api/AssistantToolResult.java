package com.sunflower.reputationrisk.assistant.api;

/** Auditable result of one read-only assistant tool invocation. */
public record AssistantToolResult<T>(
        AssistantTool tool,
        boolean success,
        long durationMs,
        String resourcePublicId,
        String errorType,
        T data
) { }
