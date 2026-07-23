package com.sunflower.reputationrisk.event.aggregation;

import java.util.List;

public record EventAggregationExecution(
        String traceId, String aggregationKey, boolean dryRun, int inputCount, int validAnalysisCount, int aggregatedCount,
        int skippedCount, int failedCount, int eventCount, int relationCount, int singletonEventCount, int maxEventSize,
        List<ContentProcessResult> contentResults, List<EventClusterPlan> events
) { }
