package com.sunflower.reputationrisk.event.risk.scoring;

import com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.RiskLevel;
import java.math.BigDecimal;

public final class RiskLevelResolver {
    public RiskLevel resolve(BigDecimal score) {
        if (score == null) return null;
        if (score.compareTo(new BigDecimal("40")) < 0) return RiskLevel.LOW;
        if (score.compareTo(new BigDecimal("60")) < 0) return RiskLevel.MEDIUM;
        if (score.compareTo(new BigDecimal("80")) < 0) return RiskLevel.HIGH;
        return RiskLevel.CRITICAL;
    }
}
