package com.sunflower.reputationrisk.event.aggregation;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "opinion.event-aggregation")
public class EventAggregationProperties {
    private boolean enabled;
    private String aggregationKey = "rule-event-cluster-v2";
    private String demoManifest = "docs/demo/M2_DEMO_CONTENT_IDS.csv";
    private String dataVersion = "SUNFLOWER_MOCK_DATA_V2";
    private String analysisKey = "llm-analysis-v1";
    private int timeWindowHours = 72;
    private double textSimilarityThreshold = 0.65d;
    private double highTextSimilarityThreshold = 0.85d;
    private boolean requireBusinessMatch = true;
    private boolean allowSingletonEvent = true;
    private String singletonEventMinRiskLevel = "HIGH";
    private boolean dryRun;

    public void validate() {
        if (aggregationKey == null || aggregationKey.isBlank() || demoManifest == null || demoManifest.isBlank()
                || dataVersion == null || dataVersion.isBlank() || analysisKey == null || analysisKey.isBlank()) {
            throw new IllegalArgumentException("event aggregation key, manifest, data version, and analysis key are required");
        }
        if (timeWindowHours < 1 || timeWindowHours > 24 * 31) throw new IllegalArgumentException("time-window-hours must be between 1 and 744");
        if (textSimilarityThreshold < 0 || textSimilarityThreshold > 1 || highTextSimilarityThreshold < 0 || highTextSimilarityThreshold > 1
                || highTextSimilarityThreshold < textSimilarityThreshold) {
            throw new IllegalArgumentException("text similarity thresholds must be within [0,1] and high threshold must not be lower");
        }
        if (RiskLevelOrder.rank(singletonEventMinRiskLevel) < 0) {
            throw new IllegalArgumentException("singleton-event-min-risk-level must be a valid risk level");
        }
    }
    public boolean isEnabled() { return enabled; } public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getAggregationKey() { return aggregationKey; } public void setAggregationKey(String value) { aggregationKey = value; }
    public String getDemoManifest() { return demoManifest; } public void setDemoManifest(String value) { demoManifest = value; }
    public String getDataVersion() { return dataVersion; } public void setDataVersion(String value) { dataVersion = value; }
    public String getAnalysisKey() { return analysisKey; } public void setAnalysisKey(String value) { analysisKey = value; }
    public int getTimeWindowHours() { return timeWindowHours; } public void setTimeWindowHours(int value) { timeWindowHours = value; }
    public double getTextSimilarityThreshold() { return textSimilarityThreshold; } public void setTextSimilarityThreshold(double value) { textSimilarityThreshold = value; }
    public double getHighTextSimilarityThreshold() { return highTextSimilarityThreshold; } public void setHighTextSimilarityThreshold(double value) { highTextSimilarityThreshold = value; }
    public boolean isRequireBusinessMatch() { return requireBusinessMatch; } public void setRequireBusinessMatch(boolean value) { requireBusinessMatch = value; }
    public boolean isAllowSingletonEvent() { return allowSingletonEvent; } public void setAllowSingletonEvent(boolean value) { allowSingletonEvent = value; }
    public String getSingletonEventMinRiskLevel() { return singletonEventMinRiskLevel; } public void setSingletonEventMinRiskLevel(String value) { singletonEventMinRiskLevel = value; }
    public boolean isDryRun() { return dryRun; } public void setDryRun(boolean value) { dryRun = value; }
}
