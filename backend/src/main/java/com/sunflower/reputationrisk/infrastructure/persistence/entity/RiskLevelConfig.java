package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RiskLevelConfig {
    private Long id; private Long ruleSetId; private String riskLevel; private BigDecimal minScore; private BigDecimal maxScore;
    private Integer observationHours; private Boolean manualReviewRequired; private LocalDateTime createdAt; private LocalDateTime updatedAt;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Long getRuleSetId() { return ruleSetId; } public void setRuleSetId(Long ruleSetId) { this.ruleSetId = ruleSetId; }
    public String getRiskLevel() { return riskLevel; } public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public BigDecimal getMinScore() { return minScore; } public void setMinScore(BigDecimal minScore) { this.minScore = minScore; }
    public BigDecimal getMaxScore() { return maxScore; } public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }
    public Integer getObservationHours() { return observationHours; } public void setObservationHours(Integer observationHours) { this.observationHours = observationHours; }
    public Boolean getManualReviewRequired() { return manualReviewRequired; } public void setManualReviewRequired(Boolean manualReviewRequired) { this.manualReviewRequired = manualReviewRequired; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
