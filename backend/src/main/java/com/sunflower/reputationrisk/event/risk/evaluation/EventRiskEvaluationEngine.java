package com.sunflower.reputationrisk.event.risk.evaluation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Independent M4-C2 evaluator. It accepts fixed member relations and never modifies aggregation or scoring. */
public final class EventRiskEvaluationEngine {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public EventRiskEvaluationReport evaluate(List<EventRiskEvaluationCase> cases) {
        List<ResolvedCase> resolved = cases.stream().map(this::resolve).toList();
        List<Pair> current = resolved.stream().map(value -> new Pair(value.actualCurrent(), value.predictedCurrent())).toList();
        List<Pair> potential = resolved.stream().map(value -> new Pair(value.actualPotential(), value.predictedPotential())).toList();
        Map<String, ClassificationMetrics> groups = new TreeMap<>();
        for (String group : List.of("SINGLE_MEMBER", "MULTI_MEMBER")) {
            List<ResolvedCase> subset = resolved.stream().filter(value -> value.group().equals(group)).toList();
            groups.put("CURRENT_" + group, metrics(subset.stream().map(value -> new Pair(value.actualCurrent(), value.predictedCurrent())).toList()));
            groups.put("POTENTIAL_" + group, metrics(subset.stream().map(value -> new Pair(value.actualPotential(), value.predictedPotential())).toList()));
        }
        return new EventRiskEvaluationReport(metrics(current), metrics(potential), Map.copyOf(groups),
                buckets(resolved, true), buckets(resolved, false),
                resolved.stream().filter(ResolvedCase::missingLabel).count(), resolved.stream().mapToLong(ResolvedCase::invalidLabels).sum());
    }

    private ResolvedCase resolve(EventRiskEvaluationCase value) {
        Aggregate current = aggregate(value.primaryMembers(), true); Aggregate potential = aggregate(value.primaryMembers(), false);
        Parse predictedCurrent = parse(value.predictedCurrentRiskLevel()); Parse predictedPotential = parse(value.predictedPotentialRiskLevel());
        return new ResolvedCase(current.value(), potential.value(), predictedCurrent.value(), predictedPotential.value(),
                value.confidence(), value.dataCompleteness(), value.primaryMembers().size() < 2 ? "SINGLE_MEMBER" : "MULTI_MEMBER",
                current.missing() || potential.missing(), current.invalid() + potential.invalid() + predictedCurrent.invalid() + predictedPotential.invalid());
    }

    private Aggregate aggregate(List<PrimaryContentGroundTruth> members, boolean current) {
        RiskSeverity highest = null; boolean missing = members.isEmpty(); long invalid = 0;
        for (PrimaryContentGroundTruth member : members) {
            Parse label = parse(current ? member.currentRiskLevel() : member.potentialRiskLevel());
            invalid += label.invalid(); if (label.value() == null) { missing = true; continue; }
            if (highest == null || label.value().ordinal() > highest.ordinal()) highest = label.value();
        }
        return invalid > 0 || missing ? new Aggregate(null, true, invalid) : new Aggregate(highest, highest == null, 0);
    }

    private Parse parse(String raw) { return new Parse(RiskSeverity.parse(raw).orElse(null), RiskSeverity.isInvalid(raw) ? 1 : 0); }

    private ClassificationMetrics metrics(List<Pair> pairs) {
        List<Pair> valid = pairs.stream().filter(value -> value.actual() != null && value.predicted() != null).toList();
        Map<String, Map<String, Long>> matrix = matrix(valid);
        if (valid.isEmpty()) return new ClassificationMetrics(0, matrix, null, null, null, null, null, null, null, null, 0, null);
        long total = valid.size(), correct = valid.stream().filter(value -> value.actual() == value.predicted()).count();
        BigDecimal macroP = BigDecimal.ZERO, macroR = BigDecimal.ZERO, macroF = BigDecimal.ZERO, weighted = BigDecimal.ZERO;
        for (RiskSeverity label : RiskSeverity.values()) {
            long tp = count(valid, label, label), fp = valid.stream().filter(value -> value.actual() != label && value.predicted() == label).count();
            long fn = valid.stream().filter(value -> value.actual() == label && value.predicted() != label).count(); long support = tp + fn;
            BigDecimal precision = divide(tp, tp + fp), recall = divide(tp, tp + fn), f1 = f1(precision, recall);
            macroP = macroP.add(precision); macroR = macroR.add(recall); macroF = macroF.add(f1); weighted = weighted.add(f1.multiply(BigDecimal.valueOf(support)));
        }
        long tpHigh = valid.stream().filter(value -> value.actual().highOrCritical() && value.predicted().highOrCritical()).count();
        long predictedHigh = valid.stream().filter(value -> value.predicted().highOrCritical()).count();
        long actualHigh = valid.stream().filter(value -> value.actual().highOrCritical()).count();
        long severe = valid.stream().filter(value -> value.actual().highOrCritical() && !value.predicted().highOrCritical()).count();
        BigDecimal mae = valid.stream().map(value -> BigDecimal.valueOf(Math.abs(value.actual().ordinal() - value.predicted().ordinal())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(total), 6, RoundingMode.HALF_UP);
        return new ClassificationMetrics(total, matrix, divide(correct, total), macroP.divide(BigDecimal.valueOf(4), 6, RoundingMode.HALF_UP),
                macroR.divide(BigDecimal.valueOf(4), 6, RoundingMode.HALF_UP), macroF.divide(BigDecimal.valueOf(4), 6, RoundingMode.HALF_UP),
                weighted.divide(BigDecimal.valueOf(total), 6, RoundingMode.HALF_UP), mae, nullableDivide(tpHigh, predictedHigh),
                nullableDivide(tpHigh, actualHigh), severe, divide(severe, total));
    }

    private Map<String, Map<String, Long>> matrix(List<Pair> pairs) {
        Map<String, Map<String, Long>> result = new TreeMap<>();
        for (RiskSeverity actual : RiskSeverity.values()) { Map<String, Long> row = new TreeMap<>(); for (RiskSeverity predicted : RiskSeverity.values()) row.put(predicted.name(), count(pairs, actual, predicted)); result.put(actual.name(), Map.copyOf(row)); }
        return Map.copyOf(result);
    }
    private List<QualityBucket> buckets(List<ResolvedCase> values, boolean confidence) {
        List<QualityBucket> result = new ArrayList<>();
        for (int index = 0; index < 4; index++) { BigDecimal low = BigDecimal.valueOf(index).multiply(new BigDecimal("0.25")); BigDecimal high = low.add(new BigDecimal("0.25")); int bucketIndex = index;
            List<ResolvedCase> bucket = values.stream().filter(value -> { BigDecimal score = confidence ? value.confidence() : value.completeness(); return score != null && score.compareTo(low) >= 0 && (bucketIndex == 3 ? score.compareTo(BigDecimal.ONE) <= 0 : score.compareTo(high) < 0); }).toList();
            List<Pair> pairs = bucket.stream().map(value -> new Pair(value.actualCurrent(), value.predictedCurrent())).filter(value -> value.actual() != null && value.predicted() != null).toList();
            long correct = pairs.stream().filter(value -> value.actual() == value.predicted()).count(); result.add(new QualityBucket("[" + low + "," + (index == 3 ? "1" : high) + (index == 3 ? "]" : ")"), bucket.size(), pairs.size(), pairs.isEmpty() ? null : divide(correct, pairs.size()))); }
        return List.copyOf(result);
    }
    private long count(List<Pair> values, RiskSeverity actual, RiskSeverity predicted) { return values.stream().filter(value -> value.actual() == actual && value.predicted() == predicted).count(); }
    private BigDecimal divide(long a, long b) { return b == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(a).divide(BigDecimal.valueOf(b), 6, RoundingMode.HALF_UP); }
    private BigDecimal nullableDivide(long a, long b) { return b == 0 ? null : divide(a, b); }
    private BigDecimal f1(BigDecimal precision, BigDecimal recall) { return precision.add(recall).signum() == 0 ? BigDecimal.ZERO : precision.multiply(recall).multiply(BigDecimal.valueOf(2)).divide(precision.add(recall), 6, RoundingMode.HALF_UP); }
    private record Parse(RiskSeverity value, long invalid) { }
    private record Aggregate(RiskSeverity value, boolean missing, long invalid) { }
    private record Pair(RiskSeverity actual, RiskSeverity predicted) { }
    private record ResolvedCase(RiskSeverity actualCurrent, RiskSeverity actualPotential, RiskSeverity predictedCurrent,
                                RiskSeverity predictedPotential, BigDecimal confidence, BigDecimal completeness,
                                String group, boolean missingLabel, long invalidLabels) { }
}
