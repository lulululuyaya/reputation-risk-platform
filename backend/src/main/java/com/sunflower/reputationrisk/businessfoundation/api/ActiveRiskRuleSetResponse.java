package com.sunflower.reputationrisk.businessfoundation.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ActiveRiskRuleSetResponse(String ruleSetCode, Integer versionNo, String status, String ruleSource,
                                        LocalDateTime effectiveFrom, LocalDateTime effectiveTo, String changeReason,
                                        List<RiskLevelResponse> levels, List<RiskTriggerResponse> triggers) {
    public record RiskLevelResponse(String riskLevel, BigDecimal minScore, BigDecimal maxScore,
                                    Integer observationHours, Boolean manualReviewRequired) { }
    public record RiskTriggerResponse(String triggerCode, BigDecimal scoreDelta, String forcedMinLevel,
                                      Boolean manualReviewRequired, Boolean enabled) { }
}
