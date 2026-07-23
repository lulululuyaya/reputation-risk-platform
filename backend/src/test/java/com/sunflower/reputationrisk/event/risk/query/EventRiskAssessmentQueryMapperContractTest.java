package com.sunflower.reputationrisk.event.risk.query;

import com.sunflower.reputationrisk.infrastructure.persistence.mapper.EventRiskAssessmentQueryMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.TypeAliasRegistry;
import org.junit.jupiter.api.Test;
import java.io.InputStream;
import static org.assertj.core.api.Assertions.assertThat;

class EventRiskAssessmentQueryMapperContractTest {
    @Test
    void definesOnlyPublicEventCodeReadQueriesWithStableAssessmentOrdering() throws Exception {
        Configuration configuration = new Configuration();
        TypeAliasRegistry aliases = configuration.getTypeAliasRegistry();
        aliases.registerAlias("EventRiskAssessment", "com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment");
        try (InputStream xml = getClass().getResourceAsStream("/mapper/EventRiskAssessmentQueryMapper.xml")) {
            assertThat(xml).isNotNull();
            new XMLMapperBuilder(xml, configuration, "mapper/EventRiskAssessmentQueryMapper.xml", configuration.getSqlFragments()).parse();
        }
        String namespace = EventRiskAssessmentQueryMapper.class.getName();
        assertThat(configuration.hasStatement(namespace + ".findInternalEventIdByEventCode")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findLatestByEventCode")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".countHistoryByEventCode")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findHistoryByEventCode")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findHistoryByEventCodeAscending")).isTrue();
        String latest = configuration.getMappedStatement(namespace + ".findLatestByEventCode").getBoundSql(java.util.Map.of(
                "eventPublicId", "EVT-test", "assessmentKey", "event-risk-baseline-v1")).getSql();
        String history = configuration.getMappedStatement(namespace + ".findHistoryByEventCode").getBoundSql(java.util.Map.of(
                "eventPublicId", "EVT-test", "assessmentKey", "event-risk-baseline-v1", "limit", 20, "offset", 0)).getSql();
        String historyAscending = configuration.getMappedStatement(namespace + ".findHistoryByEventCodeAscending").getBoundSql(java.util.Map.of(
                "eventPublicId", "EVT-test", "assessmentKey", "event-risk-baseline-v1", "limit", 20, "offset", 0)).getSql();
        assertThat(latest).contains("event.event_code = ?", "ORDER BY assessment.assessment_time DESC, assessment.id DESC");
        assertThat(history).contains("event.event_code = ?", "ORDER BY assessment.assessment_time DESC, assessment.id DESC", "LIMIT ? OFFSET ?");
        assertThat(historyAscending).contains("event.event_code = ?", "ORDER BY assessment.assessment_time ASC, assessment.id ASC", "LIMIT ? OFFSET ?");
    }
}
