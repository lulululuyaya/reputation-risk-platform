package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record PotentialRiskAssessmentResponse(BigDecimal score, String levelCode, BigDecimal escalationProbability,
                                              BigDecimal availableWeight) { }
