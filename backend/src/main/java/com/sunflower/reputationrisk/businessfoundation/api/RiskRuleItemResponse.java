package com.sunflower.reputationrisk.businessfoundation.api;

import java.math.BigDecimal;

public record RiskRuleItemResponse(
        String itemCode,
        String itemType,
        String itemName,
        String riskLevelCode,
        BigDecimal scoreMin,
        BigDecimal scoreMax,
        Integer observationHours,
        String triggerField,
        String triggerOperator,
        String triggerValue,
        String actionCode
) {
}
