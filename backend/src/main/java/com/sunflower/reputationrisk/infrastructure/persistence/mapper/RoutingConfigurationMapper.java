package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.routing.persistence.EscalationRuleRow;
import com.sunflower.reputationrisk.routing.persistence.RoutingMappingRow;
import com.sunflower.reputationrisk.routing.persistence.RoutingRuleSetRow;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface RoutingConfigurationMapper {
    RoutingRuleSetRow findPublishedAt(@Param("effectiveAt") LocalDateTime effectiveAt);
    List<RoutingMappingRow> findMappingsByRuleSetId(@Param("ruleSetId") long ruleSetId);
    List<EscalationRuleRow> findEscalationRulesByRuleSetId(@Param("ruleSetId") long ruleSetId);
}
