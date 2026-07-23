package com.sunflower.reputationrisk.businessfoundation.api;

import java.time.LocalDateTime;
import java.util.List;

public record EffectiveRiskRuleSetResponse(
        String ruleSetCode,
        Integer versionNo,
        String status,
        LocalDateTime effectiveFrom,
        LocalDateTime effectiveTo,
        String changeReason,
        List<RiskRuleItemResponse> items
) {
}
