package com.sunflower.reputationrisk.event.risk.query;

import com.sunflower.reputationrisk.event.risk.api.EventRiskAssessmentPageResponse;
import com.sunflower.reputationrisk.event.risk.api.EventRiskAssessmentResponse;
import com.sunflower.reputationrisk.event.risk.api.EventRiskAssessmentSummaryResponse;
import com.sunflower.reputationrisk.opinion.api.PageInfoResponse;
import java.util.List;

/** Read-only M4-C1 orchestration. It neither invokes the scorer nor starts the assessment runner. */
public final class EventRiskAssessmentQueryService {
    public static final String ASSESSMENT_KEY = "event-risk-baseline-v1";
    private final EventRiskAssessmentQueryRepository repository;
    private final EventRiskAssessmentResponseMapper mapper;

    public EventRiskAssessmentQueryService(EventRiskAssessmentQueryRepository repository,
                                           EventRiskAssessmentResponseMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public EventRiskAssessmentResponse latest(EventPublicId eventId) {
        requireEvent(eventId);
        return repository.findLatest(eventId, ASSESSMENT_KEY).map(value -> mapper.detail(value, eventId.value()))
                .orElseThrow(() -> new EventRiskAssessmentNotFoundException(eventId));
    }

    public EventRiskAssessmentPageResponse history(EventPublicId eventId, int pageNo, int pageSize,
                                                   String sortDirection) {
        requireEvent(eventId);
        validatePage(pageNo, pageSize, sortDirection);
        EventRiskAssessmentQueryRepository.HistorySlice slice = repository.findHistory(eventId, ASSESSMENT_KEY,
                pageSize, (long) (pageNo - 1) * pageSize, sortDirection == null ? "DESC" : sortDirection);
        List<EventRiskAssessmentSummaryResponse> items = slice.items().stream().map(value -> mapper.summary(value, eventId.value())).toList();
        return new EventRiskAssessmentPageResponse(items,
                new PageInfoResponse(pageNo, pageSize, slice.totalCount(),
                        (int) Math.ceil((double) slice.totalCount() / pageSize)));
    }

    private void requireEvent(EventPublicId eventId) {
        if (!repository.eventExists(eventId)) throw new EventRiskEventNotFoundException(eventId);
    }
    private void validatePage(int pageNo, int pageSize, String sortDirection) {
        if (pageNo < 1 || pageSize < 1 || pageSize > 100) throw new IllegalArgumentException("pageNo or pageSize is invalid");
        if (sortDirection != null && !"DESC".equals(sortDirection) && !"ASC".equals(sortDirection)) {
            throw new IllegalArgumentException("sortDirection must be ASC or DESC");
        }
    }
}
