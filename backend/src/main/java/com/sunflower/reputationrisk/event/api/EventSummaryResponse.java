package com.sunflower.reputationrisk.event.api;

public record EventSummaryResponse(
        String eventId, String eventCode, String title, String summary, String status, String businessCategoryCode,
        String businessCategoryName, String issueCode, String currentRiskLevel, String potentialRiskLevel, String riskAssessmentSource,
        String eventSentiment, String priorityLevel, long contentCount, java.util.List<String> platforms, String firstPublishedAt,
        String lastPublishedAt, String representativeContentId, EventDepartmentResponse primaryDepartment,
        String updatedAt, Integer version
) { }
