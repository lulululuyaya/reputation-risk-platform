package com.sunflower.reputationrisk.analysis.rule;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record RuleAnalysisResult(boolean relevant, String contentType, String sentiment, String businessCategoryCode,
                                 String issueCode, Map<String, Boolean> signals, BigDecimal currentRiskScore,
                                 BigDecimal potentialRiskScore, String currentRiskLevel, String potentialRiskLevel,
                                 boolean manualReviewRequired, BigDecimal confidence, List<RuleEvidence> evidence) { }
