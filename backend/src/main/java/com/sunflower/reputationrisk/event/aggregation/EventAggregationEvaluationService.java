package com.sunflower.reputationrisk.event.aggregation;

import java.util.*;

public class EventAggregationEvaluationService {
    public EventAggregationEvaluationMetrics evaluate(Map<String, String> predictedEventByContent, Map<String, String> truthEventByContent,
                                                      Map<String, String> issueByContent) {
        Set<String> contents = new TreeSet<>();
        contents.addAll(predictedEventByContent.keySet());
        contents.addAll(truthEventByContent.keySet());
        List<String> ids = List.copyOf(contents);
        long predictedPairs = 0, truthPairs = 0, truePositive = 0, falseMerge = 0, missedMerge = 0;
        Map<String, IssuePairStats> issueStats = new TreeMap<>();
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                String a = ids.get(i), b = ids.get(j);
                boolean predictedSame = Objects.equals(predictedEventByContent.get(a), predictedEventByContent.get(b))
                        && predictedEventByContent.get(a) != null;
                boolean truthSame = Objects.equals(truthEventByContent.get(a), truthEventByContent.get(b))
                        && truthEventByContent.get(a) != null;
                if (predictedSame) predictedPairs++;
                if (truthSame) truthPairs++;
                if (predictedSame && truthSame) truePositive++;
                if (predictedSame && !truthSame) falseMerge++;
                if (!predictedSame && truthSame) missedMerge++;
                String issue = issueByContent.getOrDefault(a, "UNCLASSIFIED");
                if (Objects.equals(issue, issueByContent.getOrDefault(b, "UNCLASSIFIED"))) {
                    issueStats.computeIfAbsent(issue, key -> new IssuePairStats()).add(predictedSame, truthSame);
                }
            }
        }
        double precision = predictedPairs == 0 ? 0d : (double) truePositive / predictedPairs;
        double recall = truthPairs == 0 ? 0d : (double) truePositive / truthPairs;
        double f1 = precision + recall == 0d ? 0d : 2d * precision * recall / (precision + recall);
        Map<Integer, Long> sizeDistribution = sizeDistribution(predictedEventByContent);
        long singleton = sizeDistribution.getOrDefault(1, 0L);
        long eventCount = sizeDistribution.values().stream().mapToLong(Long::longValue).sum();
        Map<String, EventAggregationEvaluationMetrics.IssueMetrics> byIssue = new TreeMap<>();
        issueStats.forEach((issue, stats) -> byIssue.put(issue, stats.metrics()));
        return new EventAggregationEvaluationMetrics(round(precision), round(recall), round(f1), falseMerge, missedMerge,
                eventCount == 0 ? 0d : round((double) singleton / eventCount), sizeDistribution, byIssue);
    }

    private Map<Integer, Long> sizeDistribution(Map<String, String> eventByContent) {
        Map<String, Long> sizes = new HashMap<>();
        for (String event : eventByContent.values()) if (event != null) sizes.merge(event, 1L, Long::sum);
        Map<Integer, Long> distribution = new TreeMap<>();
        for (Long size : sizes.values()) distribution.merge(size.intValue(), 1L, Long::sum);
        return distribution;
    }
    private double round(double value) { return Math.round(value * 1_000_000d) / 1_000_000d; }

    private static final class IssuePairStats {
        long predictedPairs, truthPairs, truePositive, falseMerge, missedMerge;
        void add(boolean predictedSame, boolean truthSame) {
            if (predictedSame) predictedPairs++;
            if (truthSame) truthPairs++;
            if (predictedSame && truthSame) truePositive++;
            if (predictedSame && !truthSame) falseMerge++;
            if (!predictedSame && truthSame) missedMerge++;
        }
        EventAggregationEvaluationMetrics.IssueMetrics metrics() {
            double precision = predictedPairs == 0 ? 0d : (double) truePositive / predictedPairs;
            double recall = truthPairs == 0 ? 0d : (double) truePositive / truthPairs;
            double f1 = precision + recall == 0d ? 0d : 2d * precision * recall / (precision + recall);
            return new EventAggregationEvaluationMetrics.IssueMetrics(roundLocal(precision), roundLocal(recall), roundLocal(f1), falseMerge, missedMerge);
        }
        private double roundLocal(double value) { return Math.round(value * 1_000_000d) / 1_000_000d; }
    }
}

record EventAggregationEvaluationMetrics(double pairwisePrecision, double pairwiseRecall, double pairwiseF1,
                                         long falseMergeCount, long missedMergeCount, double singletonEventRatio,
                                         Map<Integer, Long> eventSizeDistribution,
                                         Map<String, IssueMetrics> byIssueCode) {
    record IssueMetrics(double precision, double recall, double f1, long falseMergeCount, long missedMergeCount) { }
}
