package com.sunflower.reputationrisk.event.aggregation;

import java.util.OptionalDouble;

interface EventSemanticEmbeddingService {
    EventSemanticEmbeddingService DISABLED = new EventSemanticEmbeddingService() { };

    default OptionalDouble similarity(EventAggregationContent left, EventAggregationContent right) { return OptionalDouble.empty(); }
    default String modelName() { return null; }
    default String degradationReason() { return "EMBEDDING_DISABLED"; }
    default boolean enabled() { return false; }
}
