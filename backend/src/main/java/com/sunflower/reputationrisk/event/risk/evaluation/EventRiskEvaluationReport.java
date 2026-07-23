package com.sunflower.reputationrisk.event.risk.evaluation;

import java.util.List;
import java.util.Map;

public record EventRiskEvaluationReport(ClassificationMetrics currentRisk, ClassificationMetrics potentialRisk,
                                        Map<String, ClassificationMetrics> memberGroups,
                                        List<QualityBucket> confidenceBuckets,
                                        List<QualityBucket> completenessBuckets,
                                        long missingLabelCount, long invalidLabelCount) { }
