package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class EventContentRelation {
    private Long id;
    private String publicId;
    private Long eventId;
    private Long contentId;
    private String relationTypeCode;
    private Boolean primary;
    private BigDecimal relationConfidence;
    private LocalDateTime relatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public Long getContentId() { return contentId; }
    public void setContentId(Long contentId) { this.contentId = contentId; }
    public String getRelationTypeCode() { return relationTypeCode; }
    public void setRelationTypeCode(String relationTypeCode) { this.relationTypeCode = relationTypeCode; }
    public Boolean getPrimary() { return primary; }
    public void setPrimary(Boolean primary) { this.primary = primary; }
    public BigDecimal getRelationConfidence() { return relationConfidence; }
    public void setRelationConfidence(BigDecimal relationConfidence) { this.relationConfidence = relationConfidence; }
    public LocalDateTime getRelatedAt() { return relatedAt; }
    public void setRelatedAt(LocalDateTime relatedAt) { this.relatedAt = relatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
