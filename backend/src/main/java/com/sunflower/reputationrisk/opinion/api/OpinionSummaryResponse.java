package com.sunflower.reputationrisk.opinion.api;

/** Flat list DTO frozen for the opinion overview page. Nullable values represent unavailable source data. */
public record OpinionSummaryResponse(
        String contentId, String title, String summary,
        String platformCode, String platformName, String platformNatureCode,
        String publisherName, String publisherType, Boolean publisherVerified, Long followerCount,
        String publishedAt, Long likeCount, Long favoriteCount, Long commentCount, Long shareCount,
        Boolean isRelevant, String businessCategoryCode, String businessCategoryName,
        String currentRiskLevel, String potentialRiskLevel, String analysisStatus,
        String eventId, String eventStatus, String primaryDepartmentCode, String primaryDepartmentName
) { }
