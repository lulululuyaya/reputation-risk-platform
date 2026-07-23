package com.sunflower.reputationrisk.event.trend;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(TrendPredictionProperties.class)
class TrendPredictionConfiguration {
    @Bean TrendPredictionEngine trendPredictionEngine(TrendPredictionProperties properties){return new TrendPredictionEngine(properties);}
}
