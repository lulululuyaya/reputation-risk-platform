package com.sunflower.reputationrisk.opinion.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Read projection only; it deliberately has no Ground Truth columns. */
public record OpinionQueryRow(
        String contentId, String title, String contentText, String sourceUrl, String sourceContentId, LocalDateTime publishedAt,
        String platformCode, String platformName, String platformNatureCode,
        String publisherId, String sourceAccountId, String publisherName, String publisherType, Boolean publisherVerified,
        Long followerCount, String profileUrl,
        LocalDateTime metricSnapshotAt, Long likeCount, Long favoriteCount, Long commentCount, Long repostCount,
        Long shareCount, Long viewCount,
        String analysisStatus, String analysisId, String analysisKey, Integer analysisVersion, String relevanceCode,
        String sentimentCode, String businessCategoryCode, String businessCategoryName, String issueCode,
        String currentRiskLevel, String potentialRiskLevel, BigDecimal currentRiskScore, BigDecimal potentialRiskScore,
        BigDecimal confidence, Boolean manualReviewSuggested, String analysisSourceCode, String modelName,
        String modelVersion, String promptVersion, LocalDateTime analyzedAt,
        String eventId, String eventCode, String eventTitle, String eventStatus, String eventCurrentRiskLevel,
        String eventPotentialRiskLevel, Boolean isSimulated, String dataVersion
) { }
