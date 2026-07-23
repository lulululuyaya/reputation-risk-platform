package com.sunflower.reputationrisk.analysis.agent;

import java.time.LocalDateTime;
import java.util.Objects;

/** Trusted envelope fields plus untrusted source text. Ground Truth is deliberately absent. */
public record AnalysisAgentRequest(
        String sourceContentId,
        String platformCode,
        String publisherType,
        String title,
        String content,
        String commentSummary,
        LocalDateTime publishedAt,
        LatestMetrics latestMetrics,
        String traceId
) {
    public AnalysisAgentRequest {
        sourceContentId = requireText(sourceContentId, "sourceContentId");
        platformCode = requireText(platformCode, "platformCode");
        publisherType = requireText(publisherType, "publisherType");
        title = Objects.requireNonNull(title, "title");
        content = requireText(content, "content");
        commentSummary = Objects.requireNonNull(commentSummary, "commentSummary");
        publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
        latestMetrics = Objects.requireNonNull(latestMetrics, "latestMetrics");
        traceId = requireText(traceId, "traceId");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
