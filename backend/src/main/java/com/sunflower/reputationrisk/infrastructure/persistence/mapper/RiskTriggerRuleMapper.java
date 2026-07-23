package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface RiskTriggerRuleMapper {
    List<RiskTriggerRule> findEnabledByRuleSetId(@Param("ruleSetId") long ruleSetId);
}
