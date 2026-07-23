package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.time.LocalDateTime;

public class RawPublicOpinion {
    private Long id;
    private String publicId;
    private Long platformId;
    private Long publisherId;
    private String sourceContentId;
    private String contentTypeCode;
    private String title;
    private String contentText;
    private String cleanedText;
    private String sourceUrl;
    private String mediaTypeCode;
    private String mediaResources;
    private LocalDateTime publishedAt;
    private LocalDateTime collectedAt;
    private LocalDateTime importedAt;
    private String rawPayload;
    private Boolean simulated;
    private String dataVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Long getPlatformId() { return platformId; }
    public void setPlatformId(Long platformId) { this.platformId = platformId; }
    public Long getPublisherId() { return publisherId; }
    public void setPublisherId(Long publisherId) { this.publisherId = publisherId; }
    public String getSourceContentId() { return sourceContentId; }
    public void setSourceContentId(String sourceContentId) { this.sourceContentId = sourceContentId; }
    public String getContentTypeCode() { return contentTypeCode; }
    public void setContentTypeCode(String contentTypeCode) { this.contentTypeCode = contentTypeCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContentText() { return contentText; }
    public void setContentText(String contentText) { this.contentText = contentText; }
    public String getCleanedText() { return cleanedText; }
    public void setCleanedText(String cleanedText) { this.cleanedText = cleanedText; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getMediaTypeCode() { return mediaTypeCode; }
    public void setMediaTypeCode(String mediaTypeCode) { this.mediaTypeCode = mediaTypeCode; }
    public String getMediaResources() { return mediaResources; }
    public void setMediaResources(String mediaResources) { this.mediaResources = mediaResources; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getCollectedAt() { return collectedAt; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
    public LocalDateTime getImportedAt() { return importedAt; }
    public void setImportedAt(LocalDateTime importedAt) { this.importedAt = importedAt; }
    public String getRawPayload() { return rawPayload; }
    public void setRawPayload(String rawPayload) { this.rawPayload = rawPayload; }
    public Boolean getSimulated() { return simulated; }
    public void setSimulated(Boolean simulated) { this.simulated = simulated; }
    public String getDataVersion() { return dataVersion; }
    public void setDataVersion(String dataVersion) { this.dataVersion = dataVersion; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
