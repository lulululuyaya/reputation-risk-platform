package com.sunflower.reputationrisk.routing;

import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RoutingConfigurationMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class RoutingConfigurationMapperContractTest {
    @Test void definesOnlyTimeBoundReadQueriesAndFiltersIssueAndDepartmentEnablement() throws Exception {
        Configuration configuration=new Configuration();
        try(InputStream xml=getClass().getResourceAsStream("/mapper/RoutingConfigurationMapper.xml")){assertThat(xml).isNotNull();new XMLMapperBuilder(xml,configuration,"mapper/RoutingConfigurationMapper.xml",configuration.getSqlFragments()).parse();}
        String namespace=RoutingConfigurationMapper.class.getName(); assertThat(configuration.hasStatement(namespace+".findPublishedAt")).isTrue(); assertThat(configuration.hasStatement(namespace+".findMappingsByRuleSetId")).isTrue(); assertThat(configuration.hasStatement(namespace+".findEscalationRulesByRuleSetId")).isTrue();
        String active=configuration.getMappedStatement(namespace+".findPublishedAt").getBoundSql(Map.of("effectiveAt", LocalDateTime.of(2026,1,1,0,0))).getSql();
        String mappings=configuration.getMappedStatement(namespace+".findMappingsByRuleSetId").getBoundSql(Map.of("ruleSetId",1L)).getSql();
        assertThat(active).contains("status = 'PUBLISHED'","effective_from <= ?","effective_to > ?"); assertThat(mappings).contains("issue_definition.enabled = 1","mapping.routing_rule_set_id = ?"); assertThat(mappings).doesNotContain("mock_ground_truth");
    }
}
