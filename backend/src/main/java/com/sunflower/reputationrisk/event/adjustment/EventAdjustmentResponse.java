package com.sunflower.reputationrisk.event.adjustment;

import java.util.List;
import java.util.Map;

public final class EventAdjustmentResponse {
    private EventAdjustmentResponse() { }
    public record AllowedAction(String code, boolean enabled, String disabledReasonCode, List<String> requiredInput) { }
    public record Preview(boolean allowed, List<String> prohibitedReasons, Map<String, Long> contentCounts,
                          long expectedContentCount, long duplicateContentCount, List<String> businessCategoryConflicts,
                          List<String> issueCodeConflicts, List<String> riskConflicts, String estimatedBusinessCategoryCode,
                          String estimatedIssueCode, String estimatedCurrentRiskLevel, String estimatedPotentialRiskLevel,
                          List<String> impactHints) { }
    public record Result(String adjustmentRecordCode, String operationType, String targetEventCode,
                         List<String> newEventCodes, List<String> sourceEventCodes, boolean idempotentReplay) { }
    public record Record(String adjustmentRecordCode, String operationType, List<String> sourceEventCodes,
                         String targetEventCode, List<String> newEventCodes, int movedContentCount, String reason,
                         String operatorUserId, String operatorRole, String operatedAt) { }
}
