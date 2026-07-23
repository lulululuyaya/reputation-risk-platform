package com.sunflower.reputationrisk.event.query;

import java.time.LocalDateTime;

public record EventQueryRow(
        Long internalEventId, String eventId, String eventCode, String title, String summary, String status, String businessCategoryCode,
        String businessCategoryName, String issueCode, String currentRiskLevel, String potentialRiskLevel, String riskAssessmentSource,
        String eventSentiment, String priorityLevel, Long contentCount, String platformCodes, LocalDateTime firstPublishedAt,
        LocalDateTime lastPublishedAt, String representativeContentId, LocalDateTime createdAt, LocalDateTime updatedAt,
        Integer version
) { }
