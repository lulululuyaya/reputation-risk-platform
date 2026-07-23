package com.sunflower.reputationrisk.event.api;

import java.math.BigDecimal;

public record EventContentAnalysisResponse(String analysisKey, String analysisStatus, String relevanceCode,
                                           String sentimentCode, String businessCategoryCode, String issueCode,
                                           String currentRiskLevel, String potentialRiskLevel, BigDecimal confidence) { }
