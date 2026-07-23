package com.sunflower.reputationrisk.analysis.evaluation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Deliberately separate from the write path: this is the only M2 entry point that reads Ground
 * Truth, and it refuses incomplete persisted LLM analyses before producing a report.
 */
@Component
@Profile("agent-analysis-evaluation")
@ConditionalOnProperty(prefix = "agent-analysis", name = "evaluation-enabled", havingValue = "true")
public class LlmAnalysisEvaluationRunner implements CommandLineRunner {
    private final AgentAnalysisEvaluationService evaluation;
    private final String dataVersion;

    public LlmAnalysisEvaluationRunner(
            AgentAnalysisEvaluationService evaluation,
            @Value("${agent-analysis.data-version}") String dataVersion
    ) {
        this.evaluation = evaluation;
        this.dataVersion = dataVersion;
    }

    @Override
    public void run(String... args) {
        String filename = "SUNFLOWER_MOCK_DATA_V2".equals(dataVersion)
                ? "M2_V2_LLM_ANALYSIS_REPORT.md" : "LLM_ANALYSIS_V1_REPORT.md";
        evaluation.evaluate(dataVersion, Path.of("..", "docs", "reports", filename));
    }
}
