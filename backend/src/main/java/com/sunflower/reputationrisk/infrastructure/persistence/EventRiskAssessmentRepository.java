package com.sunflower.reputationrisk.infrastructure.persistence;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.EventRiskAssessmentMapper;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/** Append-only boundary. No update or delete operation is deliberately exposed. */
@Repository
@Profile({"local", "mock-local"})
public class EventRiskAssessmentRepository {
    private final EventRiskAssessmentMapper mapper;
    private final DistributedIdGenerator ids;
    public EventRiskAssessmentRepository(EventRiskAssessmentMapper mapper, DistributedIdGenerator ids) { this.mapper = mapper; this.ids = ids; }

    @Transactional
    public AppendResult insertIfAbsent(EventRiskAssessment proposed) {
        requireNaturalKey(proposed);
        EventRiskAssessment existing = mapper.findByInputFingerprint(proposed.getEventId(), proposed.getAssessmentKey(), proposed.getInputFingerprint());
        if (existing != null) return new AppendResult(existing, false);
        if (mapper.lockEvent(proposed.getEventId()) == null) throw new IllegalArgumentException("event does not exist: " + proposed.getEventId());
        existing = mapper.findByInputFingerprint(proposed.getEventId(), proposed.getAssessmentKey(), proposed.getInputFingerprint());
        if (existing != null) return new AppendResult(existing, false);
        proposed.setAssessmentVersion(mapper.nextAssessmentVersion(proposed.getEventId(), proposed.getAssessmentKey()));
        long id = ids.nextId();
        proposed.setId(id);
        proposed.setPublicId(PublicIdCodec.encode("ERA", null, id));
        int inserted = mapper.insertIgnore(proposed);
        EventRiskAssessment persisted = mapper.findByInputFingerprint(proposed.getEventId(), proposed.getAssessmentKey(), proposed.getInputFingerprint());
        if (persisted == null) throw new IllegalStateException("event risk assessment insert was not persisted");
        return new AppendResult(persisted, inserted == 1);
    }

    public EventRiskAssessment findLatestByEventIdAndAssessmentKey(long eventId, String assessmentKey) { return mapper.findLatestByEventIdAndAssessmentKey(eventId, assessmentKey); }
    public List<EventRiskAssessment> findHistoryByEventIdAndAssessmentKey(long eventId, String assessmentKey, int limit, long offset) {
        if (limit < 1 || limit > 200 || offset < 0) throw new IllegalArgumentException("invalid stable history page");
        return mapper.findHistoryByEventIdAndAssessmentKey(eventId, assessmentKey, limit, offset);
    }
    private void requireNaturalKey(EventRiskAssessment value) {
        if (value == null || value.getEventId() == null || value.getEventId() < 1 || blank(value.getAssessmentKey()) || blank(value.getInputFingerprint()))
            throw new IllegalArgumentException("eventId, assessmentKey, and inputFingerprint are required");
    }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    public record AppendResult(EventRiskAssessment assessment, boolean inserted) { }
}
