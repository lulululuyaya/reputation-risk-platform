package com.sunflower.reputationrisk.event.risk.feature;

import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.MetricSnapshotInput;
import com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.TrendDirection;
import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringPolicy;
import java.math.*;
import java.time.*;
import java.util.*;

/** Converts cumulative member counters to stable, event-level time points without future leakage. */
public final class MetricTrendCalculator {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    public MetricTrend calculate(Collection<Long> memberIds, List<MetricSnapshotInput> input, LocalDateTime assessmentTime, EventRiskScoringPolicy policy) {
        LocalDateTime from = assessmentTime.minus(policy.observationWindow());
        Set<Long> ids = Set.copyOf(memberIds);
        Map<Long, List<MetricSnapshotInput>> byContent = new HashMap<>();
        boolean reset = false;
        for (MetricSnapshotInput metric : input) if (ids.contains(metric.contentId()) && !metric.snapshotAt().isAfter(assessmentTime) && !metric.snapshotAt().isBefore(from) && metric.engagement() >= 0)
            byContent.computeIfAbsent(metric.contentId(), ignored -> new ArrayList<>()).add(metric);
        for (List<MetricSnapshotInput> values : byContent.values()) {
            values.sort(Comparator.comparing(MetricSnapshotInput::snapshotAt).thenComparingLong(MetricSnapshotInput::snapshotId));
            long previous = -1;
            for (MetricSnapshotInput value : values) { if (previous >= 0 && value.engagement() < previous) reset = true; previous = value.engagement(); }
        }
        TreeSet<LocalDateTime> times = new TreeSet<>();
        byContent.values().forEach(values -> values.forEach(value -> times.add(value.snapshotAt())));
        List<EventTimePoint> points = new ArrayList<>();
        for (LocalDateTime time : times) {
            long total = 0; int contributors = 0;
            for (List<MetricSnapshotInput> values : byContent.values()) {
                MetricSnapshotInput latest = values.stream().filter(value -> !value.snapshotAt().isAfter(time))
                        .max(Comparator.comparing(MetricSnapshotInput::snapshotAt).thenComparingLong(MetricSnapshotInput::snapshotId)).orElse(null);
                if (latest != null) { total += latest.engagement(); contributors++; }
            }
            if (contributors > 0) points.add(new EventTimePoint(time, total));
        }
        if (points.size() < 2) return MetricTrend.insufficient(points, reset, "LESS_THAN_TWO_EVENT_TIME_POINTS");
        EventTimePoint previous = points.get(points.size() - 2); EventTimePoint latest = points.getLast();
        long seconds = Duration.between(previous.at(), latest.at()).getSeconds();
        if (seconds <= 0) return MetricTrend.insufficient(points, reset, "ZERO_OR_NEGATIVE_TIME_INTERVAL");
        if (reset) return MetricTrend.insufficient(points, true, "COUNTER_RESET_DETECTED");
        BigDecimal growthRate = BigDecimal.valueOf(latest.value() - previous.value()).divide(BigDecimal.valueOf(Math.max(Math.abs(previous.value()), 1)), 8, RoundingMode.HALF_UP);
        BigDecimal perHour = BigDecimal.valueOf(latest.value() - previous.value()).multiply(BigDecimal.valueOf(3600)).divide(BigDecimal.valueOf(seconds), 8, RoundingMode.HALF_UP);
        BigDecimal acceleration = null;
        if (points.size() >= 3) {
            EventTimePoint earlier = points.get(points.size() - 3); long priorSeconds = Duration.between(earlier.at(), previous.at()).getSeconds();
            if (priorSeconds > 0) {
                BigDecimal priorRate = BigDecimal.valueOf(previous.value() - earlier.value()).multiply(BigDecimal.valueOf(3600)).divide(BigDecimal.valueOf(priorSeconds), 8, RoundingMode.HALF_UP);
                acceleration = perHour.subtract(priorRate).divide(BigDecimal.valueOf(Math.max(priorRate.abs().longValue(), 1)), 8, RoundingMode.HALF_UP);
            }
        }
        TrendDirection direction = secondaryOutbreak(points) ? TrendDirection.SECONDARY_OUTBREAK : ordinary(growthRate, policy);
        return new MetricTrend(points, direction, growthRate, perHour, acceleration, reset, null);
    }
    private TrendDirection ordinary(BigDecimal rate, EventRiskScoringPolicy policy) {
        if (rate.compareTo(policy.decliningThreshold()) <= 0) return TrendDirection.DECLINING;
        if (rate.compareTo(policy.slowRiseThreshold()) < 0) return TrendDirection.STABLE;
        if (rate.compareTo(policy.rapidRiseThreshold()) < 0) return TrendDirection.SLOWLY_RISING;
        return TrendDirection.RAPIDLY_RISING;
    }
    private boolean secondaryOutbreak(List<EventTimePoint> points) {
        if (points.size() < 4 || Duration.between(points.getFirst().at(), points.getLast().at()).compareTo(Duration.ofHours(6)) < 0) return false;
        List<BigDecimal> rates = new ArrayList<>();
        for (int index = 1; index < points.size(); index++) {
            long previous = points.get(index - 1).value(), current = points.get(index).value();
            rates.add(BigDecimal.valueOf(current - previous).divide(BigDecimal.valueOf(Math.max(Math.abs(previous), 1)), 8, RoundingMode.HALF_UP));
        }
        BigDecimal latest = rates.getLast();
        for (int peakIndex = 0; peakIndex < rates.size() - 2; peakIndex++) {
            BigDecimal peak = rates.get(peakIndex); if (peak.signum() <= 0) continue;
            BigDecimal low = rates.subList(peakIndex + 1, rates.size() - 1).stream().min(Comparator.naturalOrder()).orElse(peak);
            if (low.compareTo(peak.multiply(new BigDecimal("0.80"))) <= 0
                    && latest.compareTo(low.multiply(new BigDecimal("1.50"))) >= 0
                    && latest.compareTo(peak.multiply(new BigDecimal("0.80"))) >= 0) return true;
        }
        return false;
    }
    public record EventTimePoint(LocalDateTime at, long value) { }
    public record MetricTrend(List<EventTimePoint> points, TrendDirection direction, BigDecimal growthRate, BigDecimal growthPerHour,
                              BigDecimal acceleration, boolean counterResetDetected, String insufficientDataReason) {
        static MetricTrend insufficient(List<EventTimePoint> points, boolean reset, String reason) { return new MetricTrend(List.copyOf(points), TrendDirection.INSUFFICIENT_DATA, null, null, null, reset, reason); }
        public MetricTrend { points = List.copyOf(points); }
    }
}
