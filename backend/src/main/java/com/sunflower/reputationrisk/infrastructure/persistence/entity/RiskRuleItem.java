package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RiskRuleItem {
    private Long id;
    private Long ruleSetId;
    private String itemCode;
    private String itemType;
    private String itemName;
    private String riskLevelCode;
    private BigDecimal scoreMin;
    private BigDecimal scoreMax;
    private Integer observationHours;
    private String triggerField;
    private String triggerOperator;
    private String triggerValue;
    private String actionCode;
    private Integer displayOrder;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRuleSetId() { return ruleSetId; }
    public void setRuleSetId(Long ruleSetId) { this.ruleSetId = ruleSetId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getRiskLevelCode() { return riskLevelCode; }
    public void setRiskLevelCode(String riskLevelCode) { this.riskLevelCode = riskLevelCode; }
    public BigDecimal getScoreMin() { return scoreMin; }
    public void setScoreMin(BigDecimal scoreMin) { this.scoreMin = scoreMin; }
    public BigDecimal getScoreMax() { return scoreMax; }
    public void setScoreMax(BigDecimal scoreMax) { this.scoreMax = scoreMax; }
    public Integer getObservationHours() { return observationHours; }
    public void setObservationHours(Integer observationHours) { this.observationHours = observationHours; }
    public String getTriggerField() { return triggerField; }
    public void setTriggerField(String triggerField) { this.triggerField = triggerField; }
    public String getTriggerOperator() { return triggerOperator; }
    public void setTriggerOperator(String triggerOperator) { this.triggerOperator = triggerOperator; }
    public String getTriggerValue() { return triggerValue; }
    public void setTriggerValue(String triggerValue) { this.triggerValue = triggerValue; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
