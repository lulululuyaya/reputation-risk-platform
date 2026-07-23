package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Immutable persistence row for a versioned M4 risk assessment. */
public class EventRiskAssessment {
    private Long id; private String publicId; private Long eventId; private String assessmentKey; private Integer assessmentVersion; private String ruleVersion;
    private LocalDateTime assessmentTime; private String inputFingerprint; private String assessmentStatus;
    private BigDecimal currentRiskScore; private String currentRiskLevel; private BigDecimal potentialRiskScore; private String potentialRiskLevel;
    private String trendDirection; private BigDecimal escalationProbability; private BigDecimal confidence; private BigDecimal dataCompleteness;
    private String analysisSourceCode; private String featureSnapshot; private String factorContributions; private String evidence; private LocalDateTime createdAt;
    public Long getId() { return id; } public void setId(Long value) { id = value; }
    public String getPublicId() { return publicId; } public void setPublicId(String value) { publicId = value; }
    public Long getEventId() { return eventId; } public void setEventId(Long value) { eventId = value; }
    public String getAssessmentKey() { return assessmentKey; } public void setAssessmentKey(String value) { assessmentKey = value; }
    public Integer getAssessmentVersion() { return assessmentVersion; } public void setAssessmentVersion(Integer value) { assessmentVersion = value; }
    public String getRuleVersion() { return ruleVersion; } public void setRuleVersion(String value) { ruleVersion = value; }
    public LocalDateTime getAssessmentTime() { return assessmentTime; } public void setAssessmentTime(LocalDateTime value) { assessmentTime = value; }
    public String getInputFingerprint() { return inputFingerprint; } public void setInputFingerprint(String value) { inputFingerprint = value; }
    public String getAssessmentStatus() { return assessmentStatus; } public void setAssessmentStatus(String value) { assessmentStatus = value; }
    public BigDecimal getCurrentRiskScore() { return currentRiskScore; } public void setCurrentRiskScore(BigDecimal value) { currentRiskScore = value; }
    public String getCurrentRiskLevel() { return currentRiskLevel; } public void setCurrentRiskLevel(String value) { currentRiskLevel = value; }
    public BigDecimal getPotentialRiskScore() { return potentialRiskScore; } public void setPotentialRiskScore(BigDecimal value) { potentialRiskScore = value; }
    public String getPotentialRiskLevel() { return potentialRiskLevel; } public void setPotentialRiskLevel(String value) { potentialRiskLevel = value; }
    public String getTrendDirection() { return trendDirection; } public void setTrendDirection(String value) { trendDirection = value; }
    public BigDecimal getEscalationProbability() { return escalationProbability; } public void setEscalationProbability(BigDecimal value) { escalationProbability = value; }
    public BigDecimal getConfidence() { return confidence; } public void setConfidence(BigDecimal value) { confidence = value; }
    public BigDecimal getDataCompleteness() { return dataCompleteness; } public void setDataCompleteness(BigDecimal value) { dataCompleteness = value; }
    public String getAnalysisSourceCode() { return analysisSourceCode; } public void setAnalysisSourceCode(String value) { analysisSourceCode = value; }
    public String getFeatureSnapshot() { return featureSnapshot; } public void setFeatureSnapshot(String value) { featureSnapshot = value; }
    public String getFactorContributions() { return factorContributions; } public void setFactorContributions(String value) { factorContributions = value; }
    public String getEvidence() { return evidence; } public void setEvidence(String value) { evidence = value; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime value) { createdAt = value; }
}
