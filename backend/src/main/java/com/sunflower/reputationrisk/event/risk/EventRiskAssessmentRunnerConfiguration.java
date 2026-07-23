package com.sunflower.reputationrisk.event.risk;

import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringEngine;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EventRiskAssessmentProperties.class)
class EventRiskAssessmentRunnerConfiguration {
    @Bean EventRiskScoringEngine eventRiskScoringEngine(){return new EventRiskScoringEngine();}
}
