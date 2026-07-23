package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Read-only persistence mapper for M4-C risk queries.  Keeping it in the
 * mapper package prevents MyBatis from mistaking the C1 repository contract
 * for a mapper during package scanning.
 */
public interface EventRiskAssessmentQueryMapper {
    Long findInternalEventIdByEventCode(@Param("eventPublicId") String eventPublicId);

    EventRiskAssessment findLatestByEventCode(@Param("eventPublicId") String eventPublicId,
                                              @Param("assessmentKey") String assessmentKey);

    long countHistoryByEventCode(@Param("eventPublicId") String eventPublicId,
                                 @Param("assessmentKey") String assessmentKey);

    List<EventRiskAssessment> findHistoryByEventCode(@Param("eventPublicId") String eventPublicId,
                                                      @Param("assessmentKey") String assessmentKey,
                                                      @Param("limit") int limit,
                                                      @Param("offset") long offset);

    List<EventRiskAssessment> findHistoryByEventCodeAscending(@Param("eventPublicId") String eventPublicId,
                                                               @Param("assessmentKey") String assessmentKey,
                                                               @Param("limit") int limit,
                                                               @Param("offset") long offset);
}
