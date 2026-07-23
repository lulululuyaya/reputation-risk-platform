package com.sunflower.reputationrisk.event.risk.query;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import java.util.List;
import java.util.Optional;

/** Read contract keyed by the external EVT identifier; histories are ordered by assessment_time DESC, id DESC. */
public interface EventRiskAssessmentQueryRepository {
    boolean eventExists(EventPublicId eventId);
    Optional<EventRiskAssessment> findLatest(EventPublicId eventId, String assessmentKey);
    HistorySlice findHistory(EventPublicId eventId, String assessmentKey, int limit, long offset, String sortDirection);

    record HistorySlice(List<EventRiskAssessment> items, long totalCount) {
        public HistorySlice { items = List.copyOf(items == null ? List.of() : items); }
    }
}
