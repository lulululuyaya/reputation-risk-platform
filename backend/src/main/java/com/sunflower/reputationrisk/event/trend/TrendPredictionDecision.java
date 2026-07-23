package com.sunflower.reputationrisk.event.trend;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record TrendPredictionDecision(
        TrendDirection direction, Double escalationProbability, double confidence, double currentHeatScore,
        double growthScore, double crossPlatformScore, double mediaKolScore, double negativeGrowthScore,
        double sensitiveRiskScore, Map<String, Object> features, List<String> reasons,
        LocalDateTime dataStartTime, LocalDateTime dataEndTime, int snapshotCount,
        double dataCompleteness, String insufficientDataReason, boolean simulated, String dataVersion
) { }
