package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.mock.query.MockCommentRow;
import com.sunflower.reputationrisk.mock.query.MockEventRelationRow;
import com.sunflower.reputationrisk.mock.query.MockEventRow;
import com.sunflower.reputationrisk.mock.query.MockEventStatsRow;
import com.sunflower.reputationrisk.mock.query.MockGroundTruthRow;
import com.sunflower.reputationrisk.mock.query.MockMetricSnapshotRow;
import com.sunflower.reputationrisk.mock.query.MockOpinionRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface MockReadMapper {
    long countOpinions(@Param("dataVersion") String dataVersion, @Param("keyword") String keyword,
                       @Param("platformCode") String platformCode, @Param("contentTypeCode") String contentTypeCode,
                       @Param("groundTruthSentiment") String groundTruthSentiment,
                       @Param("groundTruthRiskLevel") String groundTruthRiskLevel, @Param("eventCode") String eventCode);

    List<MockOpinionRow> findOpinions(@Param("dataVersion") String dataVersion, @Param("keyword") String keyword,
                                      @Param("platformCode") String platformCode, @Param("contentTypeCode") String contentTypeCode,
                                      @Param("groundTruthSentiment") String groundTruthSentiment,
                                      @Param("groundTruthRiskLevel") String groundTruthRiskLevel, @Param("eventCode") String eventCode,
                                      @Param("limit") int limit, @Param("offset") long offset);

    MockOpinionRow findOpinionById(@Param("id") long id, @Param("dataVersion") String dataVersion);
    MockGroundTruthRow findGroundTruthByOpinionId(@Param("opinionId") long opinionId, @Param("dataVersion") String dataVersion);
    List<MockCommentRow> findCommentsByOpinionId(@Param("opinionId") long opinionId, @Param("dataVersion") String dataVersion);
    List<MockMetricSnapshotRow> findMetricsByOpinionId(@Param("opinionId") long opinionId, @Param("dataVersion") String dataVersion);

    long countEvents(@Param("dataVersion") String dataVersion, @Param("riskLevel") String riskLevel,
                     @Param("mediaInvolved") Boolean mediaInvolved, @Param("crossPlatform") Boolean crossPlatform);
    List<MockEventRow> findEvents(@Param("dataVersion") String dataVersion, @Param("riskLevel") String riskLevel,
                                  @Param("mediaInvolved") Boolean mediaInvolved, @Param("crossPlatform") Boolean crossPlatform,
                                  @Param("limit") int limit, @Param("offset") long offset);
    MockEventRow findEventById(@Param("id") long id, @Param("dataVersion") String dataVersion);
    MockEventStatsRow findEventStats(@Param("eventId") long eventId, @Param("dataVersion") String dataVersion);
    List<MockEventRelationRow> findEventRelations(@Param("eventId") long eventId, @Param("dataVersion") String dataVersion);
}
