package com.sunflower.reputationrisk.event.api;

import java.math.BigDecimal;

public record EventMachineAnalysisSummaryResponse(String analysisKey, long successfulContentCount,
                                                  String currentRiskLevel, String potentialRiskLevel, BigDecimal confidence) { }
