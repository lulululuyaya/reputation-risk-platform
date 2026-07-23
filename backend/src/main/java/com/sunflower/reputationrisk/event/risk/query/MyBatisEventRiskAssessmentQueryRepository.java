package com.sunflower.reputationrisk.event.risk.query;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.EventRiskAssessmentQueryMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

/** Concrete C1 persistence adapter: event_code is the established EVT public identifier; event_id remains internal. */
@Repository
@Profile({"local", "mock-local"})
public class MyBatisEventRiskAssessmentQueryRepository implements EventRiskAssessmentQueryRepository {
    private final EventRiskAssessmentQueryMapper mapper;
    public MyBatisEventRiskAssessmentQueryRepository(EventRiskAssessmentQueryMapper mapper) { this.mapper = mapper; }

    @Override public boolean eventExists(EventPublicId eventId) {
        return mapper.findInternalEventIdByEventCode(eventId.value()) != null;
    }
    @Override public Optional<EventRiskAssessment> findLatest(EventPublicId eventId, String assessmentKey) {
        return Optional.ofNullable(mapper.findLatestByEventCode(eventId.value(), assessmentKey));
    }
    @Override public HistorySlice findHistory(EventPublicId eventId, String assessmentKey, int limit, long offset,
                                              String sortDirection) {
        long total = mapper.countHistoryByEventCode(eventId.value(), assessmentKey);
        List<EventRiskAssessment> items = total == 0 ? List.of()
                : "ASC".equals(sortDirection)
                ? mapper.findHistoryByEventCodeAscending(eventId.value(), assessmentKey, limit, offset)
                : mapper.findHistoryByEventCode(eventId.value(), assessmentKey, limit, offset);
        return new HistorySlice(items, total);
    }
}
