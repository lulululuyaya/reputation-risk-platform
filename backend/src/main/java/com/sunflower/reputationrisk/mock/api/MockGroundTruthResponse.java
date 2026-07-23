package com.sunflower.reputationrisk.mock.api;

import java.math.BigDecimal;

public record MockGroundTruthResponse(Boolean relevant, String sentiment, String stance, String contentType,
                                      String businessTopic, String issueCode, String riskType, String coreAppeal,
                                      Boolean needHandling, String currentRiskLevel, String potentialRiskLevel,
                                      String trendDirection, Long eventId, String primaryDepartment,
                                      String assistDepartments, Boolean manualReviewRequired, BigDecimal confidence,
                                      String labelSource) { }
