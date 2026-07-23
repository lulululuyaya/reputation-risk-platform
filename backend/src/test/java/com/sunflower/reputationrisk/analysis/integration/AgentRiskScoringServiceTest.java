package com.sunflower.reputationrisk.analysis.integration;

import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResult;
import com.sunflower.reputationrisk.analysis.agent.LatestMetrics;
import com.sunflower.reputationrisk.analysis.agent.SemanticRiskSignals;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AgentRiskScoringServiceTest {

    @Test
    void mapsAgentSignalsThroughConfiguredRiskBoundariesRatherThanInventingASeverity() {
        AgentRiskScoringService.AgentRiskScores scores = new AgentRiskScoringService().calculate(
                result(), new LatestMetrics(LocalDateTime.of(2026, 7, 21, 9, 0), 100, 0, 0, 0, 1000),
                10, false, List.of(level("LOW", 0, 44), level("MEDIUM", 45, 79), level("HIGH", 80, 100)), List.of());

        assertThat(scores.currentRiskScore()).isEqualByComparingTo("45");
        assertThat(scores.currentRiskLevel()).isEqualTo("MEDIUM");
        assertThat(scores.riskSignals()).containsEntry("consumerRightsRisk", true);
        assertThat(scores.riskSignals()).containsEntry("rapidGrowth", true);
    }

    private AnalysisAgentResult result() {
        return new AnalysisAgentResult(true, "USER_POST", "NEGATIVE", "诉求", null, List.of(),
                new SemanticRiskSignals(true, false, false, false, false, false, false, false, 0.8),
                false, false, false, true, 0.8, List.of(), "fixture-agent", "fixture-v1",
                "content-analysis-agent-v1", "llm-analysis-v1", null, null, 1, 0L);
    }

    private RiskLevelConfig level(String name, int min, int max) {
        RiskLevelConfig config = new RiskLevelConfig();
        config.setRiskLevel(name);
        config.setMinScore(BigDecimal.valueOf(min));
        config.setMaxScore(BigDecimal.valueOf(max));
        return config;
    }
}
