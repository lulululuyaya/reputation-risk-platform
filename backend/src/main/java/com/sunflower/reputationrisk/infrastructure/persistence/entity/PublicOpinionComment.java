package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.time.LocalDateTime;

public class PublicOpinionComment {
    private Long id;
    private String publicId;
    private Long platformId;
    private Long contentId;
    private Long publisherId;
    private String sourceCommentId;
    private Long parentCommentId;
    private Long rootCommentId;
    private Integer commentLevel;
    private String commentText;
    private LocalDateTime publishedAt;
    private LocalDateTime collectedAt;
    private Boolean simulated;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Long getPlatformId() { return platformId; }
    public void setPlatformId(Long platformId) { this.platformId = platformId; }
    public Long getContentId() { return contentId; }
    public void setContentId(Long contentId) { this.contentId = contentId; }
    public Long getPublisherId() { return publisherId; }
    public void setPublisherId(Long publisherId) { this.publisherId = publisherId; }
    public String getSourceCommentId() { return sourceCommentId; }
    public void setSourceCommentId(String sourceCommentId) { this.sourceCommentId = sourceCommentId; }
    public Long getParentCommentId() { return parentCommentId; }
    public void setParentCommentId(Long parentCommentId) { this.parentCommentId = parentCommentId; }
    public Long getRootCommentId() { return rootCommentId; }
    public void setRootCommentId(Long rootCommentId) { this.rootCommentId = rootCommentId; }
    public Integer getCommentLevel() { return commentLevel; }
    public void setCommentLevel(Integer commentLevel) { this.commentLevel = commentLevel; }
    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getCollectedAt() { return collectedAt; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
    public Boolean getSimulated() { return simulated; }
    public void setSimulated(Boolean simulated) { this.simulated = simulated; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
