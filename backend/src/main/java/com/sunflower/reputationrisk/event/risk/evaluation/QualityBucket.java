package com.sunflower.reputationrisk.event.risk.evaluation;

import java.math.BigDecimal;

public record QualityBucket(String bucket, long count, long labeledCount, BigDecimal accuracy) { }
