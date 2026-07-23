package com.sunflower.reputationrisk.event.query;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;

class EventQueryMapperContractTest {
    @Test
    void parsesReadOnlyMapperAndDeclaresAllFormalQueries() throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream("mapper/EventQueryMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/EventQueryMapper.xml", configuration.getSqlFragments()).parse();
        }

        String namespace = EventQueryMapper.class.getName();
        assertThat(configuration.hasStatement(namespace + ".countEvents")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findEvents")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findEventByEventCode")).isTrue();
        assertThat(configuration.hasStatement(namespace + ".findContents")).isTrue();
    }

    @Test
    void readsEvtResourcesByEventCodeWithoutExcludingVisibleSimulatedEvents() throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream("mapper/EventQueryMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/EventQueryMapper.xml", configuration.getSqlFragments()).parse();
        }

        String namespace = EventQueryMapper.class.getName();
        String detail = configuration.getMappedStatement(namespace + ".findEventByEventCode")
                .getBoundSql(java.util.Map.of("eventCode", "EVT-0215NY607ZWV5")).getSql().replaceAll("\\s+", " ").toLowerCase();
        String representative = configuration.getMappedStatement(namespace + ".findRepresentative")
                .getBoundSql(java.util.Map.of("eventId", 1L)).getSql().replaceAll("\\s+", " ").toLowerCase();

        assertThat(detail).contains("where e.event_code = ?")
                .doesNotContain("e.aggregation_key", "e.is_simulated", "e.data_version");
        assertThat(representative).contains("coalesce(evt.representative_content_id")
                .doesNotContain("evt.aggregation_key");
    }

    @Test
    void eventSentimentFollowsM4SemanticDispositionAndLegacyPositiveWhitelist() throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream("mapper/EventQueryMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/EventQueryMapper.xml", configuration.getSqlFragments()).parse();
        }

        String namespace = EventQueryMapper.class.getName();
        String list = configuration.getMappedStatement(namespace + ".findEvents").getBoundSql(params()).getSql().replaceAll("\\s+", " ").toLowerCase();

        assertThat(list).contains("non_disposal_positive_or_irrelevant_content")
                .contains("semantic.selected_analysis_count > 0")
                .contains("e.issue_code = 'issue_26'")
                .contains("evt-0215ny607zwvv", "evt-0215ny607zwvw")
                .contains("then 'positive'")
                .doesNotContain("case when e.issue_code is not null")
                .doesNotContain("coalesce(semantic.event_sentiment, 'positive') = ?");
    }

    @Test
    void treatsLegacyIsPrimaryRelationsAsPrimaryContent() throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream("mapper/EventQueryMapper.xml")) {
            new XMLMapperBuilder(input, configuration, "mapper/EventQueryMapper.xml", configuration.getSqlFragments()).parse();
        }

        String namespace = EventQueryMapper.class.getName();
        String list = configuration.getMappedStatement(namespace + ".findEvents").getBoundSql(params()).getSql().replaceAll("\\s+", " ").toLowerCase();
        String contents = configuration.getMappedStatement(namespace + ".findContents").getBoundSql(java.util.Map.of(
                "eventId", 1L,
                "sortBy", "publishedAt",
                "sortDirection", "ASC",
                "limit", 20,
                "offset", 0
        )).getSql().replaceAll("\\s+", " ").toLowerCase();

        assertThat(list).contains("present_relation.relation_type_code = 'primary_content' or present_relation.is_primary = 1")
                .contains("member_count.relation_type_code = 'primary_content' or member_count.is_primary = 1");
        assertThat(contents).contains("relation.relation_type_code = 'primary_content' or relation.is_primary = 1")
                .contains("then 'primary_content'");
    }

    private java.util.Map<String, Object> params() {
        java.util.Map<String, Object> params = new java.util.HashMap<>();
        params.put("keyword", null);
        params.put("status", null);
        params.put("currentRiskLevel", null);
        params.put("potentialRiskLevel", null);
        params.put("businessCategoryCode", null);
        params.put("platformCode", null);
        params.put("publishedFrom", null);
        params.put("publishedTo", null);
        params.put("sentimentScope", "NEGATIVE");
        params.put("sortBy", "lastPublishedAt");
        params.put("sortDirection", "DESC");
        params.put("limit", 20);
        params.put("offset", 0);
        return params;
    }
}
