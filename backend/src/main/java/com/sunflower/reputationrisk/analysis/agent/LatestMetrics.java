package com.sunflower.reputationrisk.analysis.agent;

import java.time.LocalDateTime;
import java.util.Objects;

/** A read-only metrics snapshot supplied by the caller; it is not a final risk score. */
public record LatestMetrics(
        LocalDateTime snapshotAt,
        long likeCount,
        long commentCount,
        long repostCount,
        long shareCount,
        long viewCount
) {
    public LatestMetrics {
        snapshotAt = Objects.requireNonNull(snapshotAt, "snapshotAt");
        if (likeCount < 0 || commentCount < 0 || repostCount < 0 || shareCount < 0 || viewCount < 0) {
            throw new IllegalArgumentException("latest metrics must not be negative");
        }
    }
}
