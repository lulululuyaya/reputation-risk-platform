package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface RiskLevelConfigMapper {
    List<RiskLevelConfig> findByRuleSetId(@Param("ruleSetId") long ruleSetId);
}
