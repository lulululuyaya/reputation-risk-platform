package com.sunflower.reputationrisk.analysis.rule;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import com.sunflower.reputationrisk.analysis.evaluation.RuleAnalysisEvaluationService;
import java.nio.file.Path;

@Component
@Profile("rule-analysis")
@ConditionalOnProperty(prefix = "rule-analysis", name = "enabled", havingValue = "true")
public class RuleAnalysisRunner implements CommandLineRunner {
    private final RuleAnalysisService service; private final RuleAnalysisEvaluationService evaluation; private final String dataVersion; private final boolean evaluationEnabled;
    public RuleAnalysisRunner(RuleAnalysisService service, RuleAnalysisEvaluationService evaluation,
                              @Value("${rule-analysis.data-version}") String dataVersion,
                              @Value("${rule-analysis.evaluation-enabled:false}") boolean evaluationEnabled) {
        this.service=service; this.evaluation=evaluation; this.dataVersion=dataVersion; this.evaluationEnabled=evaluationEnabled;
    }
    @Override public void run(String... args) {
        service.analyzeBatch(dataVersion);
        if (evaluationEnabled) {
            evaluation.evaluate(dataVersion, Path.of("..", "docs", "reports", "RULE_ANALYSIS_V1_REPORT.md"));
        }
    }
}
