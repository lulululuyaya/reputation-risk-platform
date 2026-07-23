package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BusinessFoundationIntegrityValidatorTest {
    private final BusinessFoundationIntegrityValidator validator = new BusinessFoundationIntegrityValidator();

    @Test
    void acceptsCompleteNonOverlappingZeroToHundredIntervals() {
        assertThatCode(() -> validator.validateRiskLevels(List.of(level("LOW", 0, 39), level("MEDIUM", 40, 59),
                level("HIGH", 60, 79), level("CRITICAL", 80, 100)))).doesNotThrowAnyException();
    }

    @Test
    void rejectsGapsOrOverlaps() {
        assertThatThrownBy(() -> validator.validateRiskLevels(List.of(level("LOW", 0, 39), level("MEDIUM", 41, 59),
                level("HIGH", 60, 79), level("CRITICAL", 80, 100)))).isInstanceOf(IllegalStateException.class);
    }

    private RiskLevelConfig level(String code, int min, int max) {
        RiskLevelConfig value = new RiskLevelConfig(); value.setRiskLevel(code);
        value.setMinScore(BigDecimal.valueOf(min)); value.setMaxScore(BigDecimal.valueOf(max)); return value;
    }
}
