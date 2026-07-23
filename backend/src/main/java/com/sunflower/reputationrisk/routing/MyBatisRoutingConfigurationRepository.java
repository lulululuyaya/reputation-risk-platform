package com.sunflower.reputationrisk.routing;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RoutingConfigurationMapper;
import com.sunflower.reputationrisk.routing.persistence.EscalationRuleRow;
import com.sunflower.reputationrisk.routing.persistence.RoutingMappingRow;
import com.sunflower.reputationrisk.routing.persistence.RoutingRuleSetRow;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** MyBatis adapter filters no business decisions; the pure engine remains the decision authority. */
@Repository
@Profile({"local", "mock-local"})
public class MyBatisRoutingConfigurationRepository implements RoutingConfigurationRepository {
    private final RoutingConfigurationMapper mapper; private final ObjectMapper json;
    public MyBatisRoutingConfigurationRepository(RoutingConfigurationMapper mapper, ObjectMapper json) { this.mapper=mapper;this.json=json; }
    @Override public Optional<RoutingConfiguration> findActiveAt(LocalDateTime effectiveAt) {
        RoutingRuleSetRow set=mapper.findPublishedAt(effectiveAt); if(set==null)return Optional.empty();
        List<RoutingConfiguration.DepartmentMapping> mappings=mapper.findMappingsByRuleSetId(set.id()).stream().map(this::mapping).toList();
        List<RoutingConfiguration.EscalationRule> escalations=mapper.findEscalationRulesByRuleSetId(set.id()).stream().map(this::escalation).toList();
        return Optional.of(new RoutingConfiguration(set.ruleSetCode()+"-v"+set.versionNo(),mappings,escalations));
    }
    private RoutingConfiguration.DepartmentMapping mapping(RoutingMappingRow row){return new RoutingConfiguration.DepartmentMapping(row.publicId(),row.issueCode(),row.departmentCode(),RouteRole.valueOf(row.relationType()),row.conditionCode(),params(row.conditionParams()),row.priority(),Boolean.TRUE.equals(row.mappingEnabled()),Boolean.TRUE.equals(row.departmentEnabled()));}
    private RoutingConfiguration.EscalationRule escalation(EscalationRuleRow row){return new RoutingConfiguration.EscalationRule(row.publicId(),row.ruleCode(),row.conditionType(),params(row.conditionParams()),row.actionCode(),row.departmentCode(),row.priority(),Boolean.TRUE.equals(row.enabled()),Boolean.TRUE.equals(row.departmentEnabled()));}
    private Map<String,String> params(String value){if(value==null||value.isBlank())return Map.of();try{return json.readValue(value,new TypeReference<Map<String,String>>(){});}catch(Exception exception){throw new IllegalStateException("routing configuration JSON is invalid",exception);}}
}
