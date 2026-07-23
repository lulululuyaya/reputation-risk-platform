package com.sunflower.reputationrisk.event.risk;

import org.slf4j.Logger;import org.slf4j.LoggerFactory;import org.springframework.boot.CommandLineRunner;import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;import org.springframework.context.annotation.Profile;import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

/** Explicit local batch entry point. It has no scheduler and is double-gated by profile and property. */
@Component @Profile("event-risk-assessment") @ConditionalOnProperty(prefix="event-risk-assessment",name="enabled",havingValue="true")
class EventRiskAssessmentRunner implements CommandLineRunner {
    private static final Logger LOG=LoggerFactory.getLogger(EventRiskAssessmentRunner.class);private final EventRiskAssessmentService service;private final EventRiskAssessmentProperties properties;
    EventRiskAssessmentRunner(EventRiskAssessmentService service,EventRiskAssessmentProperties properties){this.service=service;this.properties=properties;}
    @Override public void run(String... args){if(properties.getAssessmentTime()==null||properties.getAssessmentTime().isBlank())throw new IllegalArgumentException("EVENT_RISK_ASSESSMENT_TIME is required");LocalDateTime time=LocalDateTime.parse(properties.getAssessmentTime());EventRiskAssessmentService.BatchAssessmentExecution report;if(properties.getEventId()!=null){report=EventRiskAssessmentService.BatchAssessmentExecution.of(time,java.util.List.of(service.assessEvent(properties.getEventId(),time,properties.isDryRun())));}else report=service.assessAllEligibleEvents(time,properties.isDryRun(),properties.getBatchSize());LOG.info("event_risk_assessment_summary assessmentTime={} key=event-risk-baseline-v1 ruleVersion=event-risk-rule-v1 dryRun={} scanned={} statusCounts={} currentRisk={} potentialRisk={} trends={} averageCompleteness={} averageConfidence={} failures={}",time,properties.isDryRun(),report.events().size(),report.statusCounts(),report.currentRiskLevels(),report.potentialRiskLevels(),report.trends(),report.averageCompleteness(),report.averageConfidence(),report.events().stream().filter(value->value.status()==EventRiskAssessmentService.Status.FAILED).map(value->value.eventId()+":"+value.reason()).toList());}
}
