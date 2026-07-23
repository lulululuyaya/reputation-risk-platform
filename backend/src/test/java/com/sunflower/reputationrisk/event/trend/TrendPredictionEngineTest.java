package com.sunflower.reputationrisk.event.trend;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TrendPredictionEngineTest {
    private final TrendPredictionEngine engine = new TrendPredictionEngine(new TrendPredictionProperties());

    @Test void singlePointIsInsufficientAndDoesNotInventProbability() {
        TrendPredictionDecision result = engine.predict(series(10, false), "HIGH");
        assertThat(result.direction()).isEqualTo(TrendDirection.INSUFFICIENT_DATA);
        assertThat(result.escalationProbability()).isNull();
        assertThat(result.confidence()).isLessThanOrEqualTo(.25);
    }

    @Test void sustainedGrowthIsSlowRising() {
        TrendPredictionDecision result = engine.predict(series(4, 5, 6, 7, 8, 9), "MEDIUM");
        assertThat(result.direction()).isEqualTo(TrendDirection.SLOW_RISING);
    }

    @Test void acceleratingCrossPlatformGrowthIsRapidRising() {
        TrendPredictionDecision result = engine.predict(series(true, 2, 4, 8, 18, 42, 96), "HIGH");
        assertThat(result.direction()).isEqualTo(TrendDirection.RAPID_RISING);
        assertThat(result.reasons()).isNotEmpty();
    }

    @Test void decliningHourlyActivityIsDecreasing() {
        assertThat(engine.predict(series(32, 24, 17, 11, 7, 4), "LOW").direction()).isEqualTo(TrendDirection.DECREASING);
    }

    @Test void declineThenSecondRiseIsRebounding() {
        assertThat(engine.predict(series(25, 16, 8, 3, 7, 14), "MEDIUM").direction()).isEqualTo(TrendDirection.REBOUNDING);
    }

    @Test void constantHourlyActivityIsStableAndScoresStayBoundedAndIndependent() {
        TrendPredictionDecision result = engine.predict(series(8, 8, 8, 8, 8, 8), "LOW");
        assertThat(result.direction()).isEqualTo(TrendDirection.STABLE);
        assertThat(result.escalationProbability()).isBetween(0d, 1d);
        assertThat(result.confidence()).isBetween(0d, 1d);
        assertThat(result.escalationProbability()).isNotEqualTo(result.confidence());
    }

    private List<HourlyMetricPoint> series(double... increments) { return series(false, increments); }
    private List<HourlyMetricPoint> series(double first, boolean crossPlatform) { return series(crossPlatform, first); }
    private List<HourlyMetricPoint> series(boolean crossPlatform, double... increments) {
        List<HourlyMetricPoint> points = new ArrayList<>();
        long comments = 20;
        LocalDateTime start = LocalDateTime.of(2026, 7, 20, 0, 0);
        points.add(point(start, comments, crossPlatform));
        for (int index = 0; index < increments.length; index++) {
            comments += Math.round(increments[index]);
            points.add(point(start.plusHours(index + 1L), comments, crossPlatform));
        }
        return points;
    }
    private HourlyMetricPoint point(LocalDateTime time, long comments, boolean crossPlatform) {
        return new HourlyMetricPoint(time, comments * 2, comments, comments / 2, comments * 30, 3, 0,
                crossPlatform ? 2 : 1, .55, crossPlatform ? 1 : 0, 0, crossPlatform, .92, true, "TEST_V1");
    }
}
