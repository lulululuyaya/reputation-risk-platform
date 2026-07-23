package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class BusinessFoundationIntegrityValidator {
    public void validateRiskLevels(List<RiskLevelConfig> levels) {
        List<String> expected = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
        if (levels.size() != expected.size()) throw new IllegalStateException("Risk levels must cover LOW through CRITICAL exactly once");
        BigDecimal expectedMin = BigDecimal.ZERO;
        for (int index = 0; index < expected.size(); index++) {
            RiskLevelConfig level = levels.get(index);
            if (!expected.get(index).equals(level.getRiskLevel()) || level.getMinScore().compareTo(expectedMin) != 0
                    || level.getMaxScore().compareTo(level.getMinScore()) < 0) {
                throw new IllegalStateException("Invalid risk level interval configuration");
            }
            expectedMin = level.getMaxScore().add(BigDecimal.ONE);
        }
        if (expectedMin.compareTo(new BigDecimal("101")) != 0) throw new IllegalStateException("Risk levels must cover score 0 through 100");
    }
}
