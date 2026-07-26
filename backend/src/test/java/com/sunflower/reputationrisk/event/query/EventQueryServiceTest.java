package com.sunflower.reputationrisk.event.query;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.api.EventContentPageResponse;
import com.sunflower.reputationrisk.event.api.EventDetailResponse;
import com.sunflower.reputationrisk.event.api.EventNotFoundException;
import com.sunflower.reputationrisk.event.api.EventPageResponse;
import com.sunflower.reputationrisk.event.api.EventQueryRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventQueryServiceTest {
    private static final String EVENT_ID = "EVT-0000000000001";
    @Test
    void mapsEventAndPrimaryContentWithoutGroundTruthFields() throws Exception {
        EventQueryMapper mapper = mock(EventQueryMapper.class);
        EventQueryService service = new EventQueryService(mapper, new ObjectMapper());
        EventQueryRow event = event();
        when(mapper.countEvents(any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(1L);
        when(mapper.findEvents(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyLong())).thenReturn(List.of(event));
        when(mapper.findEventByEventCode(EVENT_ID)).thenReturn(event);
        when(mapper.findRepresentative(3001L)).thenReturn(new EventRepresentativeRow("OPN-FINANCE_OBSERVER-000000000010A", "征信记录讨论", "完整正文", "FINANCE_OBSERVER", time(), new BigDecimal("0.82")));
        when(mapper.findMemberStats(3001L)).thenReturn(new EventMemberStatsRow(2L, 2L, 2L, 4L, 3L, 3L));
        when(mapper.countSuccessfulLlmAnalyses(3001L)).thenReturn(2L);
        when(mapper.countContents(3001L)).thenReturn(2L);
        when(mapper.findContents(3001L, "publishedAt", "ASC", 20, 0L)).thenReturn(List.of(content("OPN-FINANCE_OBSERVER-000000000010A", true), content("OPN-NATION_12315-000000000011T", false)));

        EventPageResponse page = service.list(request());
        EventDetailResponse detail = service.get(EVENT_ID);
        EventContentPageResponse contents = service.contents(EVENT_ID, 1, 20, "publishedAt", "ASC");

        assertThat(page.page().totalCount()).isEqualTo(1);
        assertThat(page.items()).singleElement().satisfies(item -> {
            assertThat(item.contentCount()).isEqualTo(2L);
            assertThat(item.platforms()).containsExactly("FINANCE_OBSERVER", "NATION_12315");
            assertThat(item.primaryDepartment()).isNull();
            assertThat(item.eventSentiment()).isEqualTo("NEGATIVE");
        });
        assertThat(detail.aggregationRuleVersion()).isEqualTo("rule-event-cluster-v1");
        assertThat(detail.humanReview()).isNull();
        assertThat(detail.memberContentStats().allRelatedContentCount()).isEqualTo(4L);
        assertThat(detail.memberContentStats().allRelatedPlatformCount()).isEqualTo(3L);
        assertThat(detail.memberContentStats().allRelatedPublisherCount()).isEqualTo(3L);
        assertThat(contents.items()).extracting(item -> item.contentId()).containsExactly("OPN-FINANCE_OBSERVER-000000000010A", "OPN-NATION_12315-000000000011T");
        assertThat(contents.items()).allSatisfy(item -> assertThat(item.relationType()).isEqualTo("PRIMARY_CONTENT"));
        assertThat(contents.items()).allSatisfy(item -> {
            assertThat(item.businessCategoryCode()).isEqualTo("CREDIT_REPORT_DISPUTE");
            assertThat(item.issueCode()).isEqualTo("ISSUE_08");
        });
        assertThat(contents.items().getFirst().aggregationReasons()).containsExactly("ISSUE_CODE_MATCH", "WITHIN_TIME_WINDOW");

        String json = new ObjectMapper().writeValueAsString(detail);
        assertThat(json).doesNotContain("groundTruth", "expectedRisk", "expectedCategory", "trueLabel", "expectedEventId");
    }

    @Test
    void rejectsUnsupportedFiltersBeforeCallingMapper() {
        EventQueryMapper mapper = mock(EventQueryMapper.class);
        EventQueryService service = new EventQueryService(mapper, new ObjectMapper());
        EventQueryRequest invalid = new EventQueryRequest(1, 20, null, "INVALID", null, null, null, null, null, null, "NEGATIVE", "lastPublishedAt", "DESC");

        assertThatThrownBy(() -> service.list(invalid)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("status");
        verify(mapper, never()).countEvents(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsAnUnknownEventSentimentScopeBeforeCallingMapper() {
        EventQueryMapper mapper = mock(EventQueryMapper.class);
        EventQueryService service = new EventQueryService(mapper, new ObjectMapper());
        EventQueryRequest invalid = new EventQueryRequest(1, 20, null, null, null, null, null, null, null, null, "NEUTRAL", "lastPublishedAt", "DESC");

        assertThatThrownBy(() -> service.list(invalid)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sentimentScope");
        verify(mapper, never()).countEvents(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void reportsMissingEventInsteadOfReturningAnEmptyNormalDetail() {
        EventQueryMapper mapper = mock(EventQueryMapper.class);
        EventQueryService service = new EventQueryService(mapper, new ObjectMapper());
        when(mapper.findEventByEventCode(EVENT_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.get(EVENT_ID)).isInstanceOf(EventNotFoundException.class);
    }

    @Test
    void resolvesEvtPublicIdThroughEventCodeAndRejectsNumericInternalId() {
        EventQueryMapper mapper = mock(EventQueryMapper.class);
        EventQueryService service = new EventQueryService(mapper, new ObjectMapper());
        when(mapper.findEventByEventCode(EVENT_ID)).thenReturn(event());
        when(mapper.findRepresentative(3001L)).thenReturn(new EventRepresentativeRow("OPN-FINANCE_OBSERVER-000000000010A", "征信记录讨论", "完整正文", "FINANCE_OBSERVER", time(), new BigDecimal("0.82")));
        when(mapper.findMemberStats(3001L)).thenReturn(new EventMemberStatsRow(2L, 2L, 2L, 4L, 3L, 3L));
        when(mapper.countSuccessfulLlmAnalyses(3001L)).thenReturn(2L);

        service.get(EVENT_ID);

        verify(mapper).findEventByEventCode(EVENT_ID);
        assertThatThrownBy(() -> service.get("3001")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eventId is invalid");
        verify(mapper, never()).findEventByEventCode("3001");
    }

    private EventQueryRequest request() {
        return new EventQueryRequest(1, 20, null, null, null, null, null, null, null, null, "NEGATIVE", "lastPublishedAt", "DESC");
    }

    private EventQueryRow event() {
        return new EventQueryRow(3001L, EVENT_ID, EVENT_ID, "征信记录讨论", "完整事件摘要", "ANALYZED",
                "CREDIT_REPORT_DISPUTE", "征信异议", "ISSUE_08", "MEDIUM", "HIGH", "FORMAL_M4", "NEGATIVE", "HIGH", 2L,
                "FINANCE_OBSERVER,NATION_12315", time(), time(), "OPN-FINANCE_OBSERVER-000000000010A", time(), time(), 0);
    }

    private EventContentQueryRow content(String id, boolean representative) {
        return new EventContentQueryRow(id, "成员内容", "成员完整正文", "FINANCE_OBSERVER", "NEWS", "发布者", "MEDIA", true,
                100L, time(), 1L, 2L, 3L, 4L, 1160L, "llm-analysis-v1", "RELEVANT", "NEGATIVE",
                null, null, null, null, "MEDIUM", "HIGH", new BigDecimal("0.82"), "PRIMARY_CONTENT",
                new BigDecimal("0.90"), "{\"reasons\":[\"ISSUE_CODE_MATCH\",\"WITHIN_TIME_WINDOW\"]}", representative);
    }

    private LocalDateTime time() { return LocalDateTime.of(2026, 7, 21, 10, 0); }
}
