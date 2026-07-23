package com.sunflower.reputationrisk.event.risk.evaluation;

import java.math.BigDecimal;
import java.util.Map;

public record ClassificationMetrics(long evaluatedCount, Map<String, Map<String, Long>> confusionMatrix,
                                    BigDecimal accuracy, BigDecimal macroPrecision, BigDecimal macroRecall,
                                    BigDecimal macroF1, BigDecimal weightedF1, BigDecimal ordinalMae,
                                    BigDecimal highOrCriticalPrecision, BigDecimal highOrCriticalRecall,
                                    long severeMissCount, BigDecimal severeMissRate) { }
