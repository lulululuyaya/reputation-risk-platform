package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record RiskFactorContributionResponse(String factorCode, String dimension, BigDecimal configuredWeight,
                                             boolean available, BigDecimal normalizedWeight, BigDecimal rawScore,
                                             BigDecimal weightedScore, String source, String reason) { }
