package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RiskRuleItemMapper {
    List<RiskRuleItem> findEnabledByRuleSetId(@Param("ruleSetId") long ruleSetId);
}
