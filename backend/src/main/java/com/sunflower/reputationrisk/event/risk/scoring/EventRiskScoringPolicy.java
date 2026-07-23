package com.sunflower.reputationrisk.event.risk.scoring;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

/** Immutable candidate policy for event-risk-rule-v1. All B2 numbers live here. */
public record EventRiskScoringPolicy(
        Map<String, BigDecimal> currentWeights, Map<String, BigDecimal> potentialWeights,
        Duration observationWindow, BigDecimal slowRiseThreshold, BigDecimal rapidRiseThreshold,
        BigDecimal decliningThreshold, BigDecimal completenessCap, BigDecimal riskSignalCoverageThreshold
) {
    public static EventRiskScoringPolicy eventRiskRuleV1() {
        return new EventRiskScoringPolicy(
                Map.of("CONTENT_SENSITIVITY", bd("0.25"), "CURRENT_HEAT", bd("0.25"), "IMPACT_SCOPE", bd("0.20"), "PUBLISHER_INFLUENCE", bd("0.15"), "EVIDENCE_RELIABILITY", bd("0.15")),
                Map.of("ENGAGEMENT_GROWTH", bd("0.30"), "CROSS_PLATFORM_SPREAD", bd("0.20"), "MEDIA_KOL_INVOLVEMENT", bd("0.20"), "HISTORICAL_SIMILARITY", bd("0.15"), "SENTIMENT_ESCALATION", bd("0.15")),
                Duration.ofHours(24), bd("0.10"), bd("0.50"), bd("-0.10"), bd("0.85"), bd("0.40"));
    }
    private static BigDecimal bd(String value) { return new BigDecimal(value); }
}
