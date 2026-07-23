package com.sunflower.reputationrisk.handling.recommendation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component @ConfigurationProperties(prefix="handling.recommendation")
public class HandlingRecommendationProperties {
    private boolean modelEnabled=false; private int maxAttempts=2;
    public boolean isModelEnabled(){return modelEnabled;} public void setModelEnabled(boolean value){modelEnabled=value;}
    public int getMaxAttempts(){return maxAttempts;} public void setMaxAttempts(int value){maxAttempts=Math.max(1,Math.min(2,value));}
}
