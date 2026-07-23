package com.sunflower.reputationrisk.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Frozen response contract for the MVP chat boundary. */
public record AssistantChatResponse(
        @NotBlank String answer,
        @NotNull AssistantAnswerMode answerMode,
        List<AssistantReference> references,
        List<AssistantWarning> warnings,
        List<AssistantTool> usedTools,
        List<AssistantToolResult<? extends AssistantToolData>> toolResults,
        List<String> quickQuestions,
        List<AssistantSuggestedAction> suggestedActions
) {
    public AssistantChatResponse {
        references = List.copyOf(references == null ? List.of() : references);
        warnings = List.copyOf(warnings == null ? List.of() : warnings);
        usedTools = List.copyOf(usedTools == null ? List.of() : usedTools);
        toolResults = List.copyOf(toolResults == null ? List.of() : toolResults);
        quickQuestions = List.copyOf(quickQuestions == null ? List.of() : quickQuestions);
        suggestedActions = List.copyOf(suggestedActions == null ? List.of() : suggestedActions);
    }
}
