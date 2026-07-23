package com.sunflower.reputationrisk.event.risk.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentQueryRepository;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentQueryService;
import com.sunflower.reputationrisk.event.risk.query.EventRiskAssessmentResponseMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Read-only C1 wiring; the repository resolves public EVT identifiers to the internal event foreign key. */
@Configuration(proxyBeanMethods = false)
@Profile({"local", "mock-local"})
class EventRiskQueryConfiguration {
    @Bean
    EventRiskAssessmentResponseMapper eventRiskAssessmentResponseMapper(ObjectMapper objectMapper) {
        return new EventRiskAssessmentResponseMapper(objectMapper);
    }

    @Bean
    EventRiskAssessmentQueryService eventRiskAssessmentQueryService(EventRiskAssessmentQueryRepository repository,
                                                                     EventRiskAssessmentResponseMapper mapper) {
        return new EventRiskAssessmentQueryService(repository, mapper);
    }
}
