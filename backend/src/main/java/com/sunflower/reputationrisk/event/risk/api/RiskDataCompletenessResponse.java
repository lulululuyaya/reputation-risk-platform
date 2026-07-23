package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record RiskDataCompletenessResponse(BigDecimal overall, BigDecimal contentAnalysis, BigDecimal metrics,
                                           BigDecimal publisherInfluence, BigDecimal propagation,
                                           BigDecimal historicalSimilarity) { }
