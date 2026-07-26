package com.sunflower.reputationrisk.event.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventContentQueryRow(
        String contentId, String title, String contentText, String platformCode, String platformNatureCode,
        String publisherName, String publisherType, Boolean publisherVerified, Long followerCount,
        LocalDateTime publishedAt, Long likeCount, Long favoriteCount, Long commentCount, Long repostCount,
        Long analysisId, String analysisKey, String relevanceCode, String sentimentCode, String businessCategoryCode,
        String businessCategoryName, String issueCode, String issueName, String currentRiskLevel, String potentialRiskLevel, BigDecimal analysisConfidence,
        String relationType, BigDecimal aggregationScore, String aggregationBasis, Boolean representative
) { }
