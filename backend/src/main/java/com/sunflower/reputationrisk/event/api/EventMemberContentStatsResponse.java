package com.sunflower.reputationrisk.event.api;

public record EventMemberContentStatsResponse(
        long totalCount,
        long primaryContentCount,
        long platformCount,
        long allRelatedContentCount,
        long allRelatedPlatformCount,
        long allRelatedPublisherCount
) { }
