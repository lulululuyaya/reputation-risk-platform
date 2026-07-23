package com.sunflower.reputationrisk.event.trend;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "trend-prediction")
public class TrendPredictionProperties {
    private boolean enabled = true;
    private String aggregationCron = "0 5 * * * *";
    private String predictionCron = "0 15 * * * *";
    private int defaultWindowHours = 24;
    private int minimumSnapshotCount = 3;
    private int minimumSpanHours = 2;
    private String ruleVersion = "trend-rule-mvp-v1";
    private double stableRateThreshold = 0.08;
    private double rapidActivityMultiplier = 1.8;
    private double growthWeight = 1.2;
    private double accelerationWeight = 0.9;
    private double crossPlatformWeight = 0.8;
    private double mediaKolWeight = 0.7;
    private double negativeGrowthWeight = 0.8;
    private double sensitiveRiskWeight = 0.9;
    private double probabilityIntercept = -1.7;

    public boolean isEnabled() { return enabled; } public void setEnabled(boolean value) { enabled = value; }
    public String getAggregationCron() { return aggregationCron; } public void setAggregationCron(String value) { aggregationCron = value; }
    public String getPredictionCron() { return predictionCron; } public void setPredictionCron(String value) { predictionCron = value; }
    public int getDefaultWindowHours() { return defaultWindowHours; } public void setDefaultWindowHours(int value) { defaultWindowHours = value; }
    public int getMinimumSnapshotCount() { return minimumSnapshotCount; } public void setMinimumSnapshotCount(int value) { minimumSnapshotCount = value; }
    public int getMinimumSpanHours() { return minimumSpanHours; } public void setMinimumSpanHours(int value) { minimumSpanHours = value; }
    public String getRuleVersion() { return ruleVersion; } public void setRuleVersion(String value) { ruleVersion = value; }
    public double getStableRateThreshold() { return stableRateThreshold; } public void setStableRateThreshold(double value) { stableRateThreshold = value; }
    public double getRapidActivityMultiplier() { return rapidActivityMultiplier; } public void setRapidActivityMultiplier(double value) { rapidActivityMultiplier = value; }
    public double getGrowthWeight() { return growthWeight; } public void setGrowthWeight(double value) { growthWeight = value; }
    public double getAccelerationWeight() { return accelerationWeight; } public void setAccelerationWeight(double value) { accelerationWeight = value; }
    public double getCrossPlatformWeight() { return crossPlatformWeight; } public void setCrossPlatformWeight(double value) { crossPlatformWeight = value; }
    public double getMediaKolWeight() { return mediaKolWeight; } public void setMediaKolWeight(double value) { mediaKolWeight = value; }
    public double getNegativeGrowthWeight() { return negativeGrowthWeight; } public void setNegativeGrowthWeight(double value) { negativeGrowthWeight = value; }
    public double getSensitiveRiskWeight() { return sensitiveRiskWeight; } public void setSensitiveRiskWeight(double value) { sensitiveRiskWeight = value; }
    public double getProbabilityIntercept() { return probabilityIntercept; } public void setProbabilityIntercept(double value) { probabilityIntercept = value; }
}
