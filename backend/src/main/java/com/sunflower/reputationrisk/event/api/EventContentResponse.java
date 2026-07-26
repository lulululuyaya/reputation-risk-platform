package com.sunflower.reputationrisk.event.api;

import java.util.List;
import java.math.BigDecimal;

public record EventContentResponse(
        String contentId, String title, String textSummary, String platformCode, String platformNatureCode,
        EventContentPublisherResponse publisher, String publishedAt, Long likeCount, Long favoriteCount,
        Long commentCount, Long repostCount, EventContentAnalysisResponse latestAnalysis, String currentRiskLevel,
        String potentialRiskLevel, String issueCode, String issueName, String businessCategoryCode, String businessCategoryName, String relationType,
        BigDecimal aggregationScore, List<String> aggregationReasons, boolean representative
) { }
