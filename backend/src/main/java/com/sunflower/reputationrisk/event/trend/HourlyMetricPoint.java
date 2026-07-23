package com.sunflower.reputationrisk.event.trend;

import java.time.LocalDateTime;

public record HourlyMetricPoint(
        LocalDateTime time, long likeCount, long commentCount, long shareCount, long viewCount,
        int contentCount, int newContentCount, int platformCount, double negativeRatio,
        int mediaCount, int kolCount, boolean crossPlatform, double dataCompleteness,
        boolean simulated, String dataVersion
) {
    public double heat() {
        return likeCount * 0.15d + commentCount * 1.5d + shareCount * 2.2d + viewCount * 0.01d + newContentCount * 4d;
    }
}
