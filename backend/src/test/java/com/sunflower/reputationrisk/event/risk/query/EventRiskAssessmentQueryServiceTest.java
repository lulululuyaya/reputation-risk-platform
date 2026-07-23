package com.sunflower.reputationrisk.event.risk.query;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.api.EventRiskAssessmentPageResponse;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class EventRiskAssessmentQueryServiceTest {
    private final FakeRepository repository = new FakeRepository();
    private final EventRiskAssessmentQueryService service = new EventRiskAssessmentQueryService(repository,
            new EventRiskAssessmentResponseMapper(new ObjectMapper().findAndRegisterModules()));
    private final EventPublicId eventId = new EventPublicId("EVT-01J0000000000");

    @Test void mapsLatestWithInsufficientTrendAndNullableProbability() {
        repository.latest = row(9L, 1, LocalDateTime.of(2026, 7, 22, 9, 0), "[]", "[]", snapshot(List.of()));
        var response = service.latest(eventId);
        assertThat(response.eventId()).isEqualTo(eventId.value());
        assertThat(response.assessmentId()).isEqualTo("ERA-0000000000009");
        assertThat(response.trend().direction()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(response.trend().timePointCount()).isZero();
        assertThat(response.potentialRisk().escalationProbability()).isNull();
        assertThat(response.factorContributions()).isEmpty();
        assertThat(response.evidence()).isEmpty();
    }

    @Test void mapsStableHistoryExactlyInRepositoryOrderAndValidatesPaging() {
        EventRiskAssessment laterId = row(11L, 2, LocalDateTime.of(2026, 7, 22, 9, 0), "[]", "[]", snapshot(List.of()));
        EventRiskAssessment earlierId = row(10L, 1, LocalDateTime.of(2026, 7, 22, 9, 0), "[]", "[]", snapshot(List.of()));
        repository.history = List.of(laterId, earlierId);
        EventRiskAssessmentPageResponse page = service.history(eventId, 1, 20, "DESC");
        assertThat(page.items()).extracting(value -> value.assessmentId()).containsExactly("ERA-000000000000B", "ERA-000000000000A");
        assertThat(repository.lastLimit).isEqualTo(20);
        assertThat(repository.lastSortDirection).isEqualTo("DESC");
        service.history(eventId, 1, 20, "ASC");
        assertThat(repository.lastSortDirection).isEqualTo("ASC");
        assertThatThrownBy(() -> service.history(eventId, 0, 20, "DESC")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.history(eventId, 1, 20, "SIDEWAYS")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void distinguishesUnknownEventAndKnownEventWithoutAssessment() {
        repository.exists = false;
        assertThatThrownBy(() -> service.latest(eventId)).isInstanceOf(EventRiskEventNotFoundException.class);
        repository.exists = true;
        assertThatThrownBy(() -> service.latest(eventId)).isInstanceOf(EventRiskAssessmentNotFoundException.class);
    }

    @Test void corruptAuditJsonIsInternalMappingFailure() {
        repository.latest = row(9L, 1, LocalDateTime.now(), "not-json", "[]", snapshot(List.of()));
        assertThatThrownBy(() -> service.latest(eventId)).isInstanceOf(EventRiskAssessmentMappingException.class);
    }

    @Test void neverFallsBackToTheInternalAssessmentPrimaryKey() {
        repository.latest = row(9L, 1, LocalDateTime.now(), "[]", "[]", snapshot(List.of()));
        repository.latest.setPublicId(null);
        assertThatThrownBy(() -> service.latest(eventId))
                .isInstanceOf(EventRiskAssessmentMappingException.class)
                .hasMessageContaining("assessmentPublicId");
    }

    private EventRiskAssessment row(Long id, int version, LocalDateTime time, String contributions, String evidence, String snapshot) {
        EventRiskAssessment row = new EventRiskAssessment(); row.setId(id); row.setPublicId("ERA-000000000000" + Long.toHexString(id).toUpperCase(java.util.Locale.ROOT)); row.setEventId(77L); row.setAssessmentKey("event-risk-baseline-v1"); row.setAssessmentVersion(version); row.setRuleVersion("event-risk-rule-v1"); row.setAssessmentTime(time); row.setInputFingerprint("a".repeat(64)); row.setAssessmentStatus("PARTIAL"); row.setCurrentRiskScore(new BigDecimal("56.20")); row.setCurrentRiskLevel("MEDIUM"); row.setPotentialRiskScore(new BigDecimal("65.20")); row.setPotentialRiskLevel("HIGH"); row.setTrendDirection("INSUFFICIENT_DATA"); row.setEscalationProbability(null); row.setConfidence(new BigDecimal("0.5500")); row.setDataCompleteness(new BigDecimal("0.7000")); row.setAnalysisSourceCode("LLM_SUCCESS"); row.setFactorContributions(contributions); row.setEvidence(evidence); row.setFeatureSnapshot(snapshot); return row;
    }
    private String snapshot(List<String> metricTimes) { return "{\"completeness\":{\"contentAnalysis\":0.8,\"metrics\":0.5,\"publisher\":0.6,\"propagation\":1.0,\"historicalSimilarity\":0.0},\"metricTimePoints\":" + metricTimesJson(metricTimes) + "}"; }
    private String metricTimesJson(List<String> values) { return "[" + values.stream().map(value -> "{\"at\":\"" + value + "\"}").collect(java.util.stream.Collectors.joining(",")) + "]"; }
    private static final class FakeRepository implements EventRiskAssessmentQueryRepository {
        boolean exists = true; EventRiskAssessment latest; List<EventRiskAssessment> history = List.of(); int lastLimit; String lastSortDirection;
        public boolean eventExists(EventPublicId value) { return exists; }
        public Optional<EventRiskAssessment> findLatest(EventPublicId value, String key) { return Optional.ofNullable(latest); }
        public HistorySlice findHistory(EventPublicId value, String key, int limit, long offset, String sortDirection) { lastLimit = limit; lastSortDirection = sortDirection; return new HistorySlice(history, history.size()); }
    }
}
