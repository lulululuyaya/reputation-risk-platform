package com.sunflower.reputationrisk.analysis.integration;

import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.analysis.agent.LatestMetrics;
import com.sunflower.reputationrisk.analysis.agent.SemanticRiskSignals;
import com.sunflower.reputationrisk.analysis.rule.RiskScoreCalculator;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Combines validated Agent semantic signals with configured score boundaries and observable trends. */
public class AgentRiskScoringService {
    private final RiskScoreCalculator calculator = new RiskScoreCalculator();

    public AgentRiskScores calculate(
            AnalysisAgentResult result,
            LatestMetrics latestMetrics,
            long previousEngagement,
            boolean crossPlatformSignal,
            List<RiskLevelConfig> levels,
            List<RiskTriggerRule> triggers
    ) {
        Map<String, Boolean> signals = signals(result, latestMetrics, previousEngagement, crossPlatformSignal);
        RiskScoreCalculator.Scores scores = calculator.calculate(
                result.sentiment(), result.contentType(), signals, engagement(latestMetrics), previousEngagement, levels, triggers);
        return new AgentRiskScores(scores.current(), scores.potential(), scores.currentLevel(), scores.potentialLevel(),
                scores.manualReviewRequired(), Map.copyOf(signals));
    }

    public Map<String, Boolean> signals(
            AnalysisAgentResult result,
            LatestMetrics latestMetrics,
            long previousEngagement,
            boolean crossPlatformSignal
    ) {
        SemanticRiskSignals source = result.semanticRiskSignals();
        Map<String, Boolean> signals = new LinkedHashMap<>();
        signals.put("consumerRightsRisk", source.consumerRightsRisk());
        signals.put("legalRisk", source.legalRisk());
        signals.put("regulatoryRisk", source.regulatoryRisk());
        signals.put("dataSecurityRisk", source.dataSecurityRisk());
        signals.put("fundSecurityRisk", source.fundSecurityRisk());
        signals.put("suspectedFraudRisk", source.suspectedFraudRisk());
        signals.put("misleadingMarketingRisk", source.misleadingMarketingRisk());
        signals.put("collectionComplianceRisk", source.collectionComplianceRisk());
        signals.put("mediaInvolved", result.mediaInvolved());
        signals.put("regulatoryInvolved", result.regulatoryInvolved());
        long latestEngagement = engagement(latestMetrics);
        signals.put("rapidGrowth", latestEngagement > 30 && latestEngagement >= previousEngagement * 2);
        signals.put("crossPlatformSignal", crossPlatformSignal);
        signals.put("secondaryOutbreak", false);
        return signals;
    }

    public long engagement(LatestMetrics metrics) {
        return metrics.likeCount() + metrics.commentCount() + metrics.repostCount() + metrics.shareCount();
    }

    public record AgentRiskScores(
            BigDecimal currentRiskScore,
            BigDecimal potentialRiskScore,
            String currentRiskLevel,
            String potentialRiskLevel,
            boolean manualReviewRequired,
            Map<String, Boolean> riskSignals
    ) {
    }
}
