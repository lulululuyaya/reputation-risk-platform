package com.sunflower.reputationrisk.event.aggregation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

record EventAggregationPlan(
        List<EventClusterPlan> events, List<ContentProcessResult> processed, int inputCount, int validAnalysisCount
) { }

record EventClusterPlan(
        List<EventAggregationContent> members, EventAggregationContent representative, String fingerprint,
        String eventTitle, String eventSummary, String businessCategory, String issueCode, String currentRisk,
        String potentialRisk, LocalDateTime startAt, LocalDateTime endAt, Map<Long, MatchExplanation> explanations
) { }

record ContentProcessResult(long contentId, String status, String reasonCode) { }

record MatchExplanation(double score, boolean issueCodeMatched, boolean businessCategoryMatched, double textSimilarity,
                        long timeDifferenceHours, boolean sameSourceUrl, List<String> reasons) { }
