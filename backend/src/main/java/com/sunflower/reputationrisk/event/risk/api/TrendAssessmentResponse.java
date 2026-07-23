package com.sunflower.reputationrisk.event.risk.api;

import java.math.BigDecimal;

public record TrendAssessmentResponse(String direction, int timePointCount, BigDecimal observationWindowHours) { }
