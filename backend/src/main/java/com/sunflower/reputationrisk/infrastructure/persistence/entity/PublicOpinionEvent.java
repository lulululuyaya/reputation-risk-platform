package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.time.LocalDateTime;

public class PublicOpinionEvent {
    private Long id;
    private String publicId;
    private String eventCode;
    private String eventTitle;
    private String eventSummary;
    private String businessTopicCode;
    private String issueCode;
    private String currentRiskLevel;
    private String potentialRiskLevel;
    private String priorityCode;
    private String statusCode;
    private LocalDateTime eventStartAt;
    private LocalDateTime eventEndAt;
    private Integer version;
    private Boolean active;
    private Long mergedIntoEventId;
    private Boolean simulated;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public String getEventCode() { return eventCode; }
    public void setEventCode(String eventCode) { this.eventCode = eventCode; }
    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }
    public String getEventSummary() { return eventSummary; }
    public void setEventSummary(String eventSummary) { this.eventSummary = eventSummary; }
    public String getBusinessTopicCode() { return businessTopicCode; }
    public void setBusinessTopicCode(String businessTopicCode) { this.businessTopicCode = businessTopicCode; }
    public String getIssueCode() { return issueCode; }
    public void setIssueCode(String issueCode) { this.issueCode = issueCode; }
    public String getCurrentRiskLevel() { return currentRiskLevel; }
    public void setCurrentRiskLevel(String currentRiskLevel) { this.currentRiskLevel = currentRiskLevel; }
    public String getPotentialRiskLevel() { return potentialRiskLevel; }
    public void setPotentialRiskLevel(String potentialRiskLevel) { this.potentialRiskLevel = potentialRiskLevel; }
    public String getPriorityCode() { return priorityCode; }
    public void setPriorityCode(String priorityCode) { this.priorityCode = priorityCode; }
    public String getStatusCode() { return statusCode; }
    public void setStatusCode(String statusCode) { this.statusCode = statusCode; }
    public LocalDateTime getEventStartAt() { return eventStartAt; }
    public void setEventStartAt(LocalDateTime eventStartAt) { this.eventStartAt = eventStartAt; }
    public LocalDateTime getEventEndAt() { return eventEndAt; }
    public void setEventEndAt(LocalDateTime eventEndAt) { this.eventEndAt = eventEndAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Long getMergedIntoEventId() { return mergedIntoEventId; }
    public void setMergedIntoEventId(Long mergedIntoEventId) { this.mergedIntoEventId = mergedIntoEventId; }
    public Boolean getSimulated() { return simulated; }
    public void setSimulated(Boolean simulated) { this.simulated = simulated; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
