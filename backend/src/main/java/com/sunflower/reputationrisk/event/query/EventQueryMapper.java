package com.sunflower.reputationrisk.event.query;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** Read-only mapper. It deliberately has no mock_ground_truth reference. */
public interface EventQueryMapper {
    long countEvents(@Param("keyword") String keyword, @Param("status") String status,
                     @Param("currentRiskLevel") String currentRiskLevel, @Param("potentialRiskLevel") String potentialRiskLevel,
                     @Param("businessCategoryCode") String businessCategoryCode, @Param("platformCode") String platformCode,
                     @Param("publishedFrom") LocalDateTime publishedFrom, @Param("publishedTo") LocalDateTime publishedTo,
                     @Param("sentimentScope") String sentimentScope);

    List<EventQueryRow> findEvents(@Param("keyword") String keyword, @Param("status") String status,
                                   @Param("currentRiskLevel") String currentRiskLevel, @Param("potentialRiskLevel") String potentialRiskLevel,
                                   @Param("businessCategoryCode") String businessCategoryCode, @Param("platformCode") String platformCode,
                                   @Param("publishedFrom") LocalDateTime publishedFrom, @Param("publishedTo") LocalDateTime publishedTo,
                                   @Param("sentimentScope") String sentimentScope,
                                   @Param("sortBy") String sortBy, @Param("sortDirection") String sortDirection,
                                   @Param("limit") int limit, @Param("offset") long offset);

    /** event_code is the only public EVT-* identifier; database ids never cross this boundary. */
    EventQueryRow findEventByEventCode(@Param("eventCode") String eventCode);
    String findMergedIntoEventCode(@Param("eventId") long eventId);
    EventRepresentativeRow findRepresentative(@Param("eventId") long eventId);
    EventMemberStatsRow findMemberStats(@Param("eventId") long eventId);
    long countSuccessfulLlmAnalyses(@Param("eventId") long eventId);
    long countContents(@Param("eventId") long eventId);
    List<EventContentQueryRow> findContents(@Param("eventId") long eventId, @Param("sortBy") String sortBy,
                                            @Param("sortDirection") String sortDirection, @Param("limit") int limit,
                                            @Param("offset") long offset);
}
