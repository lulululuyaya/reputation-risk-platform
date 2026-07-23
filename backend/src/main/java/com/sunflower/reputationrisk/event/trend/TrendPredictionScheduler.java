package com.sunflower.reputationrisk.event.trend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile({"local","mock-local"})
@ConditionalOnProperty(prefix="trend-prediction",name="enabled",havingValue="true",matchIfMissing=true)
public class TrendPredictionScheduler {
    private static final Logger log=LoggerFactory.getLogger(TrendPredictionScheduler.class);private final TrendPredictionService service;
    public TrendPredictionScheduler(TrendPredictionService service){this.service=service;}
    @Scheduled(cron="${trend-prediction.aggregation-cron:0 5 * * * *}") public void aggregate(){for(String event:service.automaticCandidates())try{service.aggregateOnly(event);}catch(RuntimeException ex){log.warn("Event hourly aggregation failed for {}",event,ex);}}
    @Scheduled(cron="${trend-prediction.prediction-cron:0 15 * * * *}") public void predict(){for(String event:service.automaticCandidates())try{service.recalculate(event,"TREND_SCHEDULER",true);}catch(RuntimeException ex){log.warn("Event trend prediction failed for {}",event,ex);}}
}
