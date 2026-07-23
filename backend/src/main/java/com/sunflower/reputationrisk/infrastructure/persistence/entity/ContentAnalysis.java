package com.sunflower.reputationrisk.infrastructure.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ContentAnalysis {
    private Long id;
    private String publicId;
    private Long contentId;
    private Integer analysisVersion;
    private String relevanceCode;
    private String contentCategoryCode;
    private String sentimentCode;
    private String businessTopicCode;
    private String riskLevelCode;
    private String riskTypeCode;
    private Boolean complaint;
    private Boolean involvesRegulation;
    private Boolean mediaReport;
    private Boolean officialResponse;
    private Boolean needManualReview;
    private String manualReviewReason;
    private BigDecimal confidence;
    private String analysisSourceCode;
    private String modelName;
    private String promptVersion;
    private String labelVersion;
    private String resultJson;
    private LocalDateTime analyzedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Long getContentId() { return contentId; }
    public void setContentId(Long contentId) { this.contentId = contentId; }
    public Integer getAnalysisVersion() { return analysisVersion; }
    public void setAnalysisVersion(Integer analysisVersion) { this.analysisVersion = analysisVersion; }
    public String getRelevanceCode() { return relevanceCode; }
    public void setRelevanceCode(String relevanceCode) { this.relevanceCode = relevanceCode; }
    public String getContentCategoryCode() { return contentCategoryCode; }
    public void setContentCategoryCode(String contentCategoryCode) { this.contentCategoryCode = contentCategoryCode; }
    public String getSentimentCode() { return sentimentCode; }
    public void setSentimentCode(String sentimentCode) { this.sentimentCode = sentimentCode; }
    public String getBusinessTopicCode() { return businessTopicCode; }
    public void setBusinessTopicCode(String businessTopicCode) { this.businessTopicCode = businessTopicCode; }
    public String getRiskLevelCode() { return riskLevelCode; }
    public void setRiskLevelCode(String riskLevelCode) { this.riskLevelCode = riskLevelCode; }
    public String getRiskTypeCode() { return riskTypeCode; }
    public void setRiskTypeCode(String riskTypeCode) { this.riskTypeCode = riskTypeCode; }
    public Boolean getComplaint() { return complaint; }
    public void setComplaint(Boolean complaint) { this.complaint = complaint; }
    public Boolean getInvolvesRegulation() { return involvesRegulation; }
    public void setInvolvesRegulation(Boolean involvesRegulation) { this.involvesRegulation = involvesRegulation; }
    public Boolean getMediaReport() { return mediaReport; }
    public void setMediaReport(Boolean mediaReport) { this.mediaReport = mediaReport; }
    public Boolean getOfficialResponse() { return officialResponse; }
    public void setOfficialResponse(Boolean officialResponse) { this.officialResponse = officialResponse; }
    public Boolean getNeedManualReview() { return needManualReview; }
    public void setNeedManualReview(Boolean needManualReview) { this.needManualReview = needManualReview; }
    public String getManualReviewReason() { return manualReviewReason; }
    public void setManualReviewReason(String manualReviewReason) { this.manualReviewReason = manualReviewReason; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public String getAnalysisSourceCode() { return analysisSourceCode; }
    public void setAnalysisSourceCode(String analysisSourceCode) { this.analysisSourceCode = analysisSourceCode; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }
    public String getLabelVersion() { return labelVersion; }
    public void setLabelVersion(String labelVersion) { this.labelVersion = labelVersion; }
    public String getResultJson() { return resultJson; }
    public void setResultJson(String resultJson) { this.resultJson = resultJson; }
    public LocalDateTime getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(LocalDateTime analyzedAt) { this.analyzedAt = analyzedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
