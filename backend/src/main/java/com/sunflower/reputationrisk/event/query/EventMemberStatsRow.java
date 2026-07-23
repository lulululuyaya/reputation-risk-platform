package com.sunflower.reputationrisk.event.query;

public record EventMemberStatsRow(
        Long totalCount,
        Long primaryContentCount,
        Long platformCount,
        Long allRelatedContentCount,
        Long allRelatedPlatformCount,
        Long allRelatedPublisherCount
) { }
