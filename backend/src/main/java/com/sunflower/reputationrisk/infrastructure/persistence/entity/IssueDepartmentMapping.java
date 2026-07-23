package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.time.LocalDateTime;

public class IssueDepartmentMapping {
    private Long id;
    private Long issueId;
    private Long organizationUnitId;
    private String mappingRole;
    private String conditionCode;
    private String conditionCurrentRiskMin;
    private String conditionPotentialRiskMin;
    private Boolean conditionMediaInvolved;
    private Boolean conditionCrossPlatform;
    private Boolean conditionRegulatorInvolved;
    private Boolean conditionDataSecurityRisk;
    private Boolean conditionLegalRisk;
    private Integer displayOrder;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getOrganizationUnitId() { return organizationUnitId; }
    public void setOrganizationUnitId(Long organizationUnitId) { this.organizationUnitId = organizationUnitId; }
    public String getMappingRole() { return mappingRole; }
    public void setMappingRole(String mappingRole) { this.mappingRole = mappingRole; }
    public String getConditionCode() { return conditionCode; }
    public void setConditionCode(String conditionCode) { this.conditionCode = conditionCode; }
    public String getConditionCurrentRiskMin() { return conditionCurrentRiskMin; }
    public void setConditionCurrentRiskMin(String conditionCurrentRiskMin) { this.conditionCurrentRiskMin = conditionCurrentRiskMin; }
    public String getConditionPotentialRiskMin() { return conditionPotentialRiskMin; }
    public void setConditionPotentialRiskMin(String conditionPotentialRiskMin) { this.conditionPotentialRiskMin = conditionPotentialRiskMin; }
    public Boolean getConditionMediaInvolved() { return conditionMediaInvolved; }
    public void setConditionMediaInvolved(Boolean conditionMediaInvolved) { this.conditionMediaInvolved = conditionMediaInvolved; }
    public Boolean getConditionCrossPlatform() { return conditionCrossPlatform; }
    public void setConditionCrossPlatform(Boolean conditionCrossPlatform) { this.conditionCrossPlatform = conditionCrossPlatform; }
    public Boolean getConditionRegulatorInvolved() { return conditionRegulatorInvolved; }
    public void setConditionRegulatorInvolved(Boolean conditionRegulatorInvolved) { this.conditionRegulatorInvolved = conditionRegulatorInvolved; }
    public Boolean getConditionDataSecurityRisk() { return conditionDataSecurityRisk; }
    public void setConditionDataSecurityRisk(Boolean conditionDataSecurityRisk) { this.conditionDataSecurityRisk = conditionDataSecurityRisk; }
    public Boolean getConditionLegalRisk() { return conditionLegalRisk; }
    public void setConditionLegalRisk(Boolean conditionLegalRisk) { this.conditionLegalRisk = conditionLegalRisk; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
