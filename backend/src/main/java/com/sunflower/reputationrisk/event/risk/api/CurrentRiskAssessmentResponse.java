package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record CurrentRiskAssessmentResponse(BigDecimal score, String levelCode, BigDecimal availableWeight) { }
