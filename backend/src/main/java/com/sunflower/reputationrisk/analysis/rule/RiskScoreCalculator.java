package com.sunflower.reputationrisk.analysis.rule;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class RiskScoreCalculator {
    public record Scores(BigDecimal current, BigDecimal potential, String currentLevel, String potentialLevel,
                         boolean manualReviewRequired) { }
    public Scores calculate(String sentiment, String type, Map<String, Boolean> signals, long engagement, long previous,
                            List<RiskLevelConfig> levels, List<RiskTriggerRule> triggers) {
        int current = "NEGATIVE".equals(sentiment) ? 25 : 5;
        if ("COMPLAINT_RECORD".equals(type)) current += 20;
        if (engagement >= 100) current += 10;
        current += signalScore(signals, "consumerRightsRisk", 10) + signalScore(signals, "legalRisk", 15)
                + signalScore(signals, "regulatoryRisk", 20) + signalScore(signals, "dataSecurityRisk", 20)
                + signalScore(signals, "fundSecurityRisk", 20) + signalScore(signals, "mediaInvolved", 10);
        int potential = current + signalScore(signals, "rapidGrowth", 20) + signalScore(signals, "secondaryOutbreak", 25)
                + signalScore(signals, "crossPlatformSignal", 15) + signalScore(signals, "mediaInvolved", 10);
        String forcedMinLevel = null;
        boolean manualReviewRequired = false;
        for (RiskTriggerRule trigger : triggers) if (Boolean.TRUE.equals(trigger.getEnabled())) {
            String signal = switch (trigger.getTriggerCode()) { case "RAPID_GROWTH" -> "rapidGrowth"; case "SECONDARY_OUTBREAK" -> "secondaryOutbreak"; case "CROSS_PLATFORM_SPREAD" -> "crossPlatformSignal"; default -> camel(trigger.getTriggerCode()); };
            if (Boolean.TRUE.equals(signals.get(signal))) {
                current += trigger.getScoreDelta().intValue(); potential += trigger.getScoreDelta().intValue();
                forcedMinLevel = higherLevel(forcedMinLevel, trigger.getForcedMinLevel());
                manualReviewRequired |= Boolean.TRUE.equals(trigger.getManualReviewRequired());
            }
        }
        current = bounded(current); potential = bounded(potential);
        return new Scores(BigDecimal.valueOf(current), BigDecimal.valueOf(potential),
                higherLevel(level(current, levels), forcedMinLevel), higherLevel(level(potential, levels), forcedMinLevel),
                manualReviewRequired);
    }
    private int signalScore(Map<String, Boolean> signals, String name, int score) { return Boolean.TRUE.equals(signals.get(name)) ? score : 0; }
    private int bounded(int score) { return Math.max(0, Math.min(100, score)); }
    private String level(int score, List<RiskLevelConfig> levels) { return levels.stream().filter(value -> BigDecimal.valueOf(score).compareTo(value.getMinScore()) >= 0 && BigDecimal.valueOf(score).compareTo(value.getMaxScore()) <= 0).findFirst().orElseThrow(() -> new IllegalStateException("No configured risk level for score " + score)).getRiskLevel(); }
    private String higherLevel(String first, String second) {
        if (first == null) return second;
        if (second == null) return first;
        return rank(first) >= rank(second) ? first : second;
    }
    private int rank(String level) { return switch (level) { case "LOW" -> 0; case "MEDIUM" -> 1; case "HIGH" -> 2; case "CRITICAL" -> 3; default -> throw new IllegalArgumentException("Unsupported risk level " + level); }; }
    private String camel(String code) { String[] parts = code.toLowerCase().split("_"); StringBuilder result = new StringBuilder(parts[0]); for(int i=1;i<parts.length;i++) result.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1)); return result.toString(); }
}
