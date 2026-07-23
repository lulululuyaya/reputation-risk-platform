package com.sunflower.reputationrisk.opinion.api;

import java.util.List;
import java.math.BigDecimal;

/** Opinion detail repeats its list fields and adds source, discussion, metric, assessment and linkage context. */
public record OpinionDetailResponse(
        String contentId, String title, String summary,
        String platformCode, String platformName, String platformNatureCode,
        String publisherName, String publisherType, Boolean publisherVerified, Long followerCount,
        String publishedAt, Long likeCount, Long favoriteCount, Long commentCount, Long shareCount,
        Boolean isRelevant, String businessCategoryCode, String businessCategoryName,
        String currentRiskLevel, String potentialRiskLevel, String analysisStatus,
        String eventId, String eventStatus, String primaryDepartmentCode, String primaryDepartmentName,
        String contentText, String sourceUrl, Publisher publisher, Platform platform,
        List<Comment> comments, MetricSnapshot latestMetric, MachineAnalysis machineAnalysis,
        HumanReview humanReview, EventSummary event, DataSource dataSource
) {
    public record Publisher(String publisherId, String sourceAccountId, String displayName, String publisherType,
                            Boolean verified, Long followerCount, String profileUrl) { }
    public record Platform(String platformCode, String platformName, String platformNatureCode) { }
    public record Comment(String commentId, String parentCommentId, String rootCommentId, Integer level,
                          String sourceCommentId, String content, String publishedAt,
                          String publisherName, String publisherType) { }
    public record MetricSnapshot(String snapshotAt, Long likeCount, Long favoriteCount, Long commentCount,
                                 Long repostCount, Long shareCount, Long viewCount) { }
    public record MachineAnalysis(String analysisId, String analysisKey, Integer analysisVersion, String analysisStatus,
                                  String relevanceCode, String sentimentCode, String businessCategoryCode,
                                  String issueCode, String currentRiskLevel, String potentialRiskLevel,
                                  BigDecimal currentRiskScore, BigDecimal potentialRiskScore, BigDecimal confidence,
                                  Boolean manualReviewSuggested, String analysisSourceCode, String modelName,
                                  String modelVersion, String promptVersion, String analyzedAt) { }
    /** Reserved for M4 review persistence. It is null until a formal review data source exists. */
    public record HumanReview(String reviewId, String decisionCode, String reviewerId, String reviewerName,
                              String currentRiskLevel, String potentialRiskLevel, String reason, String reviewedAt) { }
    public record EventSummary(String eventId, String eventCode, String title, String status,
                               String currentRiskLevel, String potentialRiskLevel) { }
    public record DataSource(Boolean isSimulated, String dataVersion) { }
}
