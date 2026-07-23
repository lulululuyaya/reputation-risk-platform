package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RiskTriggerRule {
    private Long id; private Long ruleSetId; private String triggerCode; private BigDecimal scoreDelta; private String forcedMinLevel;
    private Boolean manualReviewRequired; private Boolean enabled; private LocalDateTime createdAt; private LocalDateTime updatedAt;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public Long getRuleSetId() { return ruleSetId; } public void setRuleSetId(Long ruleSetId) { this.ruleSetId = ruleSetId; }
    public String getTriggerCode() { return triggerCode; } public void setTriggerCode(String triggerCode) { this.triggerCode = triggerCode; }
    public BigDecimal getScoreDelta() { return scoreDelta; } public void setScoreDelta(BigDecimal scoreDelta) { this.scoreDelta = scoreDelta; }
    public String getForcedMinLevel() { return forcedMinLevel; } public void setForcedMinLevel(String forcedMinLevel) { this.forcedMinLevel = forcedMinLevel; }
    public Boolean getManualReviewRequired() { return manualReviewRequired; } public void setManualReviewRequired(Boolean manualReviewRequired) { this.manualReviewRequired = manualReviewRequired; }
    public Boolean getEnabled() { return enabled; } public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
