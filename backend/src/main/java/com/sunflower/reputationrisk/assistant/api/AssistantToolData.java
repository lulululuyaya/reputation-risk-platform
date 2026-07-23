package com.sunflower.reputationrisk.assistant.api;

import java.math.BigDecimal;
import java.util.List;

/** Typed payloads returned by the assistant's read-only business tools. */
public sealed interface AssistantToolData permits AssistantToolData.EventContext, AssistantToolData.LatestRisk,
        AssistantToolData.LatestReview, AssistantToolData.LatestRouting, AssistantToolData.EventWorkOrders,
        AssistantToolData.EventTimeline {

    record Department(String code, String name) { }

    record EventContext(
            String eventPublicId, String title, String summary, String status,
            String businessCategoryCode, String businessCategoryName, String issueCode,
            String currentRiskLevel, String potentialRiskLevel, Department primaryDepartment,
            long memberCount, List<String> platforms, Boolean manualReviewRequired,
            List<String> dataWarnings
    ) implements AssistantToolData { }

    record LatestRisk(
            boolean exists, String riskAssessmentPublicId, String currentRiskLevel, String potentialRiskLevel,
            List<String> riskReasons, List<String> riskFeatures, List<String> missingFeatures,
            String assessmentSource, String assessmentKey, String ruleVersion,
            boolean modelResultIncluded, boolean fallbackResultIncluded, boolean mixedResult,
            BigDecimal confidence, BigDecimal dataCompleteness, String updatedAt, List<String> dataWarnings
    ) implements AssistantToolData { }

    record LatestReview(
            boolean exists, String reviewPublicId, String reviewStatus, String manualCurrentRiskLevel,
            String manualPotentialRiskLevel, String manualIssueCode, String reviewComment,
            String reviewerDisplayName, String reviewedAt, List<String> dataWarnings
    ) implements AssistantToolData { }

    record LatestRouting(
            boolean exists, String routingPublicId, Department primaryDepartment, List<Department> assistDepartments,
            List<String> routingReasons, boolean manuallyConfirmed, Boolean conflictDetected,
            boolean pendingConfirmation, String routedAt, List<String> dataWarnings
    ) implements AssistantToolData { }

    record WorkOrder(
            String workOrderPublicId, String title, String status, Department primaryDepartment,
            String assigneeDisplayName, String createdAt, String dueAt, String completedAt,
            String currentIncompleteStep, Boolean overdue, List<String> dataWarnings
    ) { }

    record EventWorkOrders(boolean exists, int count, List<WorkOrder> workOrders, List<String> dataWarnings)
            implements AssistantToolData { }

    record TimelineItem(String operationPublicId, String operationType, String summary, String operatorDisplayName,
                        String relatedPublicId, String occurredAt) { }

    record EventTimeline(boolean exists, List<TimelineItem> items, List<String> dataWarnings) implements AssistantToolData { }
}
