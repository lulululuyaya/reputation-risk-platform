package com.sunflower.reputationrisk.mock.query;

import java.math.BigDecimal;

public record MockGroundTruthRow(Long id, Long opinionId, Long eventId, Boolean relevant, String sentimentCode,
                                 String stanceCode, String contentTypeCode, String businessTopicCode, String issueCode,
                                 String riskTypeJson, String coreAppeal, Boolean needHandling, String currentRiskLevel,
                                 String potentialRiskLevel, String trendDirection, String primaryDepartment,
                                 String assistDepartmentsJson, Boolean manualReviewRequired, BigDecimal confidence,
                                 String labelSourceCode) { }
