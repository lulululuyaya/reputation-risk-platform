package com.sunflower.reputationrisk.event.aggregation;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EventAggregationProperties.class)
class EventAggregationConfiguration {
    @Bean DemoManifestReader demoManifestReader() { return new DemoManifestReader(); }
    @Bean RuleEventAggregator ruleEventAggregator(EventAggregationProperties properties) { return new RuleEventAggregator(properties); }
}
