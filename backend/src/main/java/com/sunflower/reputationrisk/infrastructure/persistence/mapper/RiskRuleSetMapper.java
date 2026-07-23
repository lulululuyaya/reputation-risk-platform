package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleSet;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface RiskRuleSetMapper {
    RiskRuleSet findEffectiveAt(@Param("at") LocalDateTime at);
}
