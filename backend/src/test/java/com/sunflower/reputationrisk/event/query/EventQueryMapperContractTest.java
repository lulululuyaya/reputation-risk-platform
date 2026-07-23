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
}
