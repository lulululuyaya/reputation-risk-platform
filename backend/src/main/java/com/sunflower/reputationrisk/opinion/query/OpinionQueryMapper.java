package com.sunflower.reputationrisk.opinion.query;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface OpinionQueryMapper {
    long count(@Param("keyword") String keyword, @Param("platformCode") String platformCode,
               @Param("businessCategoryCode") String businessCategoryCode,
               @Param("currentRiskLevel") String currentRiskLevel, @Param("potentialRiskLevel") String potentialRiskLevel,
               @Param("analysisStatus") String analysisStatus, @Param("eventId") String eventId);

    List<OpinionQueryRow> findPage(@Param("keyword") String keyword, @Param("platformCode") String platformCode,
                                   @Param("businessCategoryCode") String businessCategoryCode,
                                   @Param("currentRiskLevel") String currentRiskLevel, @Param("potentialRiskLevel") String potentialRiskLevel,
                                   @Param("analysisStatus") String analysisStatus, @Param("eventId") String eventId,
                                   @Param("sort") String sort, @Param("limit") int limit, @Param("offset") long offset);

    OpinionQueryRow findByPublicId(@Param("contentId") String contentId);
    List<OpinionCommentRow> findCommentsByPublicContentId(@Param("contentId") String contentId);
}
