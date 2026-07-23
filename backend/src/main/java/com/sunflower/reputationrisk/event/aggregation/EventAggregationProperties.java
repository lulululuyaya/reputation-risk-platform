package com.sunflower.reputationrisk.event.aggregation;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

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
    private boolean hybridEnabled;
    private boolean embeddingEnabled;
    private boolean llmReviewEnabled;
    private String embeddingModel = "local-disabled";
    private int candidateTopK = 8;
    private double autoMergeThreshold = 0.78d;
    private double autoSeparateThreshold = 0.42d;
    private double grayZoneLowerBound = 0.42d;
    private double grayZoneUpperBound = 0.78d;
    private double llmMinConfidence = 0.72d;
    private Duration llmTimeout = Duration.ofSeconds(20);
    private int llmMaxRetries = 1;
    private Weights weights = new Weights();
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
        if (candidateTopK < 1 || candidateTopK > 100) throw new IllegalArgumentException("candidate-top-k must be between 1 and 100");
        if (!between(autoSeparateThreshold) || !between(autoMergeThreshold) || autoSeparateThreshold > autoMergeThreshold) {
            throw new IllegalArgumentException("auto thresholds must be within [0,1] and separate must not exceed merge");
        }
        if (!between(grayZoneLowerBound) || !between(grayZoneUpperBound) || grayZoneLowerBound > grayZoneUpperBound) {
            throw new IllegalArgumentException("gray zone bounds must be within [0,1] and lower must not exceed upper");
        }
        if (!between(llmMinConfidence)) throw new IllegalArgumentException("llm-min-confidence must be within [0,1]");
        if (llmTimeout == null || llmTimeout.isNegative() || llmTimeout.isZero()) throw new IllegalArgumentException("llm-timeout must be positive");
        if (llmMaxRetries < 0 || llmMaxRetries > 3) throw new IllegalArgumentException("llm-max-retries must be between 0 and 3");
        weights.validate();
    }
    private boolean between(double value) { return value >= 0d && value <= 1d; }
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
    public boolean isHybridEnabled() { return hybridEnabled; } public void setHybridEnabled(boolean value) { hybridEnabled = value; }
    public boolean isEmbeddingEnabled() { return embeddingEnabled; } public void setEmbeddingEnabled(boolean value) { embeddingEnabled = value; }
    public boolean isLlmReviewEnabled() { return llmReviewEnabled; } public void setLlmReviewEnabled(boolean value) { llmReviewEnabled = value; }
    public String getEmbeddingModel() { return embeddingModel; } public void setEmbeddingModel(String value) { embeddingModel = value; }
    public int getCandidateTopK() { return candidateTopK; } public void setCandidateTopK(int value) { candidateTopK = value; }
    public double getAutoMergeThreshold() { return autoMergeThreshold; } public void setAutoMergeThreshold(double value) { autoMergeThreshold = value; }
    public double getAutoSeparateThreshold() { return autoSeparateThreshold; } public void setAutoSeparateThreshold(double value) { autoSeparateThreshold = value; }
    public double getGrayZoneLowerBound() { return grayZoneLowerBound; } public void setGrayZoneLowerBound(double value) { grayZoneLowerBound = value; }
    public double getGrayZoneUpperBound() { return grayZoneUpperBound; } public void setGrayZoneUpperBound(double value) { grayZoneUpperBound = value; }
    public double getLlmMinConfidence() { return llmMinConfidence; } public void setLlmMinConfidence(double value) { llmMinConfidence = value; }
    public Duration getLlmTimeout() { return llmTimeout; } public void setLlmTimeout(Duration value) { llmTimeout = value; }
    public int getLlmMaxRetries() { return llmMaxRetries; } public void setLlmMaxRetries(int value) { llmMaxRetries = value; }
    public Weights getWeights() { return weights; } public void setWeights(Weights value) { weights = value == null ? new Weights() : value; }
    public boolean isDryRun() { return dryRun; } public void setDryRun(boolean value) { dryRun = value; }

    public static class Weights {
        private double sourceUrl = 0.30d;
        private double issueCode = 0.18d;
        private double businessCategory = 0.10d;
        private double coreAppeal = 0.12d;
        private double textSimilarity = 0.12d;
        private double embedding = 0.12d;
        private double timeDistance = 0.06d;
        private double entityOverlap = 0.06d;
        private double propagation = 0.10d;
        private double analysisConfidence = 0.04d;
        void validate() {
            if (sourceUrl < 0 || issueCode < 0 || businessCategory < 0 || coreAppeal < 0 || textSimilarity < 0
                    || embedding < 0 || timeDistance < 0 || entityOverlap < 0 || propagation < 0 || analysisConfidence < 0) {
                throw new IllegalArgumentException("event aggregation weights must be non-negative");
            }
            if (sourceUrl + issueCode + businessCategory + coreAppeal + textSimilarity + embedding + timeDistance
                    + entityOverlap + propagation + analysisConfidence <= 0d) {
                throw new IllegalArgumentException("at least one event aggregation weight must be positive");
            }
        }
        public double getSourceUrl() { return sourceUrl; } public void setSourceUrl(double value) { sourceUrl = value; }
        public double getIssueCode() { return issueCode; } public void setIssueCode(double value) { issueCode = value; }
        public double getBusinessCategory() { return businessCategory; } public void setBusinessCategory(double value) { businessCategory = value; }
        public double getCoreAppeal() { return coreAppeal; } public void setCoreAppeal(double value) { coreAppeal = value; }
        public double getTextSimilarity() { return textSimilarity; } public void setTextSimilarity(double value) { textSimilarity = value; }
        public double getEmbedding() { return embedding; } public void setEmbedding(double value) { embedding = value; }
        public double getTimeDistance() { return timeDistance; } public void setTimeDistance(double value) { timeDistance = value; }
        public double getEntityOverlap() { return entityOverlap; } public void setEntityOverlap(double value) { entityOverlap = value; }
        public double getPropagation() { return propagation; } public void setPropagation(double value) { propagation = value; }
        public double getAnalysisConfidence() { return analysisConfidence; } public void setAnalysisConfidence(double value) { analysisConfidence = value; }
    }
}
