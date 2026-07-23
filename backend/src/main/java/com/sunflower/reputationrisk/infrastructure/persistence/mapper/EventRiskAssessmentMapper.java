package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface EventRiskAssessmentMapper {
    int insertIgnore(EventRiskAssessment assessment);
    EventRiskAssessment findByInputFingerprint(@Param("eventId") long eventId, @Param("assessmentKey") String assessmentKey, @Param("inputFingerprint") String inputFingerprint);
    EventRiskAssessment findLatestByEventIdAndAssessmentKey(@Param("eventId") long eventId, @Param("assessmentKey") String assessmentKey);
    List<EventRiskAssessment> findHistoryByEventIdAndAssessmentKey(@Param("eventId") long eventId, @Param("assessmentKey") String assessmentKey, @Param("limit") int limit, @Param("offset") long offset);
    Integer nextAssessmentVersion(@Param("eventId") long eventId, @Param("assessmentKey") String assessmentKey);
    Integer lockEvent(@Param("eventId") long eventId);
}
