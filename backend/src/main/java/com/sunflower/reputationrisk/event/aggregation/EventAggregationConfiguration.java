package com.sunflower.reputationrisk.event.aggregation;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EventAggregationProperties.class)
class EventAggregationConfiguration {
    @Bean DemoManifestReader demoManifestReader() { return new DemoManifestReader(); }
    @Bean RuleEventAggregator ruleEventAggregator(EventAggregationProperties properties,
                                                   ObjectProvider<EventSemanticEmbeddingService> embeddings,
                                                   ObjectProvider<EventGreyZoneReviewService> greyZoneReviews) {
        return new RuleEventAggregator(properties, embeddings.getIfAvailable(() -> EventSemanticEmbeddingService.DISABLED),
                greyZoneReviews.getIfAvailable(() -> EventGreyZoneReviewService.DISABLED));
    }
}
