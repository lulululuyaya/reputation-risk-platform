package com.sunflower.reputationrisk.event.risk;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "event-risk-assessment")
public class EventRiskAssessmentProperties {
    private boolean enabled; private String assessmentTime; private Long eventId; private boolean dryRun = true; private int batchSize = 100;
    public boolean isEnabled(){return enabled;}public void setEnabled(boolean value){enabled=value;} public String getAssessmentTime(){return assessmentTime;}public void setAssessmentTime(String value){assessmentTime=value;}public Long getEventId(){return eventId;}public void setEventId(Long value){eventId=value;}public boolean isDryRun(){return dryRun;}public void setDryRun(boolean value){dryRun=value;}public int getBatchSize(){return batchSize;}public void setBatchSize(int value){batchSize=value;}
}
