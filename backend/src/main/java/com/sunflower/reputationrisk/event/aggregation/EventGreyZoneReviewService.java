package com.sunflower.reputationrisk.event.aggregation;

import java.util.List;
import java.util.Optional;

interface EventGreyZoneReviewService {
    EventGreyZoneReviewService DISABLED = (candidate, representative, explanation) -> Optional.empty();

    Optional<LlmGreyZoneReview> review(EventAggregationContent candidate, EventAggregationContent representative, MatchExplanation explanation);
}

record LlmGreyZoneReview(
        boolean sameEvent,
        double confidence,
        List<String> reasons,
        List<String> conflicts,
        boolean manualReviewRequired,
        String modelName,
        String modelVersion,
        String promptVersion,
        long durationMs,
        String degradationReason
) { }
