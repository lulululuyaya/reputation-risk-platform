package com.sunflower.reputationrisk.event.api;

import java.util.List;
import com.sunflower.reputationrisk.event.adjustment.EventAdjustmentResponse;

public record EventDetailResponse(
        String eventId, String eventCode, String title, String summary, String status, String businessCategoryCode,
        String businessCategoryName, String issueCode, String currentRiskLevel, String potentialRiskLevel, String riskAssessmentSource,
        String eventSentiment, String priorityLevel, long contentCount, List<String> platforms, String firstPublishedAt, String lastPublishedAt,
        String representativeContentId, EventDepartmentResponse primaryDepartment, String updatedAt, Integer version,
        String fullSummary, EventRepresentativeContentResponse representativeContent,
        EventMemberContentStatsResponse memberContentStats, EventMachineAnalysisSummaryResponse machineAnalysisSummary,
        String aggregationRuleVersion, Void humanReview, String createdAt,
        boolean isActive, String mergedIntoEventCode, List<EventAdjustmentResponse.AllowedAction> allowedActions,
        List<EventAdjustmentResponse.Record> adjustmentRecords
) { }
