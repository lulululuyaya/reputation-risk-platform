package com.sunflower.reputationrisk.analysis.integration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Explicit batch entry point; activate only with profiles mock-local,agent-analysis and the enabled flag. */
@Component
@Profile("agent-analysis")
@ConditionalOnProperty(prefix = "agent-analysis", name = "enabled", havingValue = "true")
public class AgentAnalysisRunner implements CommandLineRunner {
    private final AnalysisOrchestrator orchestrator;
    private final String dataVersion;
    private final int parallelism;
    private final int maxContents;
    private final AgentAnalysisRunMode runMode;
    private final String contentIds;

    public AgentAnalysisRunner(
            AnalysisOrchestrator orchestrator,
            @Value("${agent-analysis.data-version}") String dataVersion,
            @Value("${agent-analysis.parallelism}") int parallelism,
            @Value("${agent-analysis.max-content}") int maxContents,
            @Value("${agent-analysis.run-mode}") AgentAnalysisRunMode runMode,
            @Value("${agent-analysis.content-ids:}") String contentIds
    ) {
        this.orchestrator = orchestrator;
        this.dataVersion = dataVersion;
        this.parallelism = parallelism;
        this.maxContents = maxContents;
        this.runMode = runMode;
        this.contentIds = contentIds;
    }

    @Override
    public void run(String... args) {
        orchestrator.analyzeBatch(dataVersion, parallelism, maxContents, runMode, parseContentIds(contentIds));
    }

    private List<Long> parseContentIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            return Arrays.stream(value.split(","))
                    .map(String::trim)
                    .filter(token -> !token.isEmpty())
                    .map(Long::parseLong)
                    .distinct()
                    .toList();
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("agent-analysis.content-ids must be a comma-separated list of numeric content IDs", exception);
        }
    }
}
