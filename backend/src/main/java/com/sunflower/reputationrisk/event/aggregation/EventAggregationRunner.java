package com.sunflower.reputationrisk.event.aggregation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Explicit local M3-A entry point. It never enables model calls. */
@Component
@Profile("event-aggregation")
@ConditionalOnProperty(prefix = "opinion.event-aggregation", name = "enabled", havingValue = "true")
class EventAggregationRunner implements CommandLineRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(EventAggregationRunner.class);
    private final EventAggregationService service;
    private final EventAggregationProperties properties;
    EventAggregationRunner(EventAggregationService service, EventAggregationProperties properties) { this.service = service; this.properties = properties; }
    @Override public void run(String... args) {
        EventAggregationExecution execution = service.aggregate();
        new EventAggregationReportWriter().write(execution, properties);
        LOGGER.info("m3_event_aggregation_summary traceId={} input={} valid={} aggregated={} skipped={} failed={} events={} relations={} singleton={} maxMembers={} dryRun={}",
                execution.traceId(), execution.inputCount(), execution.validAnalysisCount(), execution.aggregatedCount(), execution.skippedCount(),
                execution.failedCount(), execution.eventCount(), execution.relationCount(), execution.singletonEventCount(), execution.maxEventSize(), execution.dryRun());
    }
}
