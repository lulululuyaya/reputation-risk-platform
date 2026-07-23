package com.sunflower.reputationrisk.event.trend;

import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
@Profile({"local", "mock-local"})
public class TrendPredictionRepository {
    private final JdbcTemplate jdbc; private final DistributedIdGenerator ids;
    public TrendPredictionRepository(JdbcTemplate jdbc, DistributedIdGenerator ids) { this.jdbc = jdbc; this.ids = ids; }

    EventRef event(String eventCode) {
        List<EventRef> rows = jdbc.query("SELECT id,event_code,status_code,potential_risk_level,is_simulated,data_version FROM public_opinion_event WHERE event_code=?",
                (rs,n)->new EventRef(rs.getLong("id"),rs.getString("event_code"),rs.getString("status_code"),rs.getString("potential_risk_level"),rs.getBoolean("is_simulated"),rs.getString("data_version")),eventCode);
        return rows.isEmpty()?null:rows.getFirst();
    }

    TimeRange snapshotRange(long eventId, LocalDateTime cutoff) {
        return jdbc.queryForObject("SELECT MIN(snapshot.snapshot_at) start_time,MAX(snapshot.snapshot_at) end_time FROM event_content_relation relation JOIN metric_snapshot snapshot ON snapshot.content_id=relation.content_id WHERE relation.event_id=? AND snapshot.snapshot_at<=?",
                (rs,n)->new TimeRange(time(rs.getTimestamp("start_time")),time(rs.getTimestamp("end_time"))),eventId,cutoff);
    }

    List<ContentSnapshot> contentSnapshots(long eventId, LocalDateTime cutoff) {
        return jdbc.query("""
                SELECT opinion.id content_id,opinion.published_at,opinion.platform_id,opinion.is_simulated opinion_simulated,
                       opinion.data_version opinion_version,account.publisher_type_code,account.follower_count,
                       snapshot.snapshot_at,snapshot.like_count,snapshot.comment_count,snapshot.share_count,snapshot.view_count,
                       snapshot.is_simulated snapshot_simulated,snapshot.data_version snapshot_version,
                       COALESCE((SELECT analysis.sentiment_code FROM content_analysis analysis
                                 WHERE analysis.content_id=opinion.id AND analysis.analysis_status IN ('SUCCESS','PARTIAL','FALLBACK')
                                 ORDER BY analysis.analyzed_at DESC,analysis.id DESC LIMIT 1),'UNKNOWN') sentiment_code,
                       COALESCE((SELECT analysis.is_media_report FROM content_analysis analysis
                                 WHERE analysis.content_id=opinion.id AND analysis.analysis_status IN ('SUCCESS','PARTIAL','FALLBACK')
                                 ORDER BY analysis.analyzed_at DESC,analysis.id DESC LIMIT 1),0) media_report
                FROM event_content_relation relation
                JOIN raw_public_opinion opinion ON opinion.id=relation.content_id
                LEFT JOIN publisher_account account ON account.id=opinion.publisher_id
                LEFT JOIN metric_snapshot snapshot ON snapshot.content_id=opinion.id AND snapshot.snapshot_at<=?
                WHERE relation.event_id=?
                ORDER BY opinion.id,snapshot.snapshot_at
                """,(rs,n)->new ContentSnapshot(rs.getLong("content_id"),time(rs.getTimestamp("published_at")),rs.getLong("platform_id"),
                rs.getBoolean("opinion_simulated"),rs.getString("opinion_version"),rs.getString("publisher_type_code"),rs.getLong("follower_count"),
                time(rs.getTimestamp("snapshot_at")),nullableLong(rs,"like_count"),nullableLong(rs,"comment_count"),nullableLong(rs,"share_count"),nullableLong(rs,"view_count"),
                rs.getBoolean("snapshot_simulated"),rs.getString("snapshot_version"),rs.getString("sentiment_code"),rs.getBoolean("media_report")),cutoff,eventId);
    }

    void upsertHourly(long eventId, HourlyMetricPoint point, int negativeContentCount) {
        long id=ids.nextId(); String publicId=PublicIdCodec.encode("EMH",null,id);
        jdbc.update("""
                INSERT INTO event_metric_hourly (id,public_id,event_id,bucket_time,content_count,new_content_count,platform_count,like_count,comment_count,share_count,view_count,negative_content_count,negative_ratio,media_count,kol_count,cross_platform_flag,data_completeness,is_simulated,data_version)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE content_count=VALUES(content_count),new_content_count=VALUES(new_content_count),platform_count=VALUES(platform_count),like_count=VALUES(like_count),comment_count=VALUES(comment_count),share_count=VALUES(share_count),view_count=VALUES(view_count),negative_content_count=VALUES(negative_content_count),negative_ratio=VALUES(negative_ratio),media_count=VALUES(media_count),kol_count=VALUES(kol_count),cross_platform_flag=VALUES(cross_platform_flag),data_completeness=VALUES(data_completeness),is_simulated=VALUES(is_simulated),data_version=VALUES(data_version),updated_at=CURRENT_TIMESTAMP(3)
                """,id,publicId,eventId,point.time(),point.contentCount(),point.newContentCount(),point.platformCount(),point.likeCount(),point.commentCount(),point.shareCount(),point.viewCount(),negativeContentCount,
                BigDecimal.valueOf(point.negativeRatio()),point.mediaCount(),point.kolCount(),point.crossPlatform(),BigDecimal.valueOf(point.dataCompleteness()),point.simulated(),point.dataVersion());
    }

    List<HourlyMetricPoint> timeline(long eventId, LocalDateTime from, LocalDateTime to) {
        return jdbc.query("""
                SELECT bucket_time,like_count,comment_count,share_count,view_count,content_count,new_content_count,platform_count,negative_ratio,media_count,kol_count,cross_platform_flag,data_completeness,is_simulated,data_version
                FROM event_metric_hourly WHERE event_id=? AND bucket_time BETWEEN ? AND ? ORDER BY bucket_time
                """,(rs,n)->new HourlyMetricPoint(time(rs.getTimestamp("bucket_time")),rs.getLong("like_count"),rs.getLong("comment_count"),rs.getLong("share_count"),rs.getLong("view_count"),
                rs.getInt("content_count"),rs.getInt("new_content_count"),rs.getInt("platform_count"),rs.getDouble("negative_ratio"),rs.getInt("media_count"),rs.getInt("kol_count"),
                rs.getBoolean("cross_platform_flag"),rs.getDouble("data_completeness"),rs.getBoolean("is_simulated"),rs.getString("data_version")),eventId,from,to);
    }

    Map<String,Object> latestPrediction(long eventId) {
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM event_prediction_record WHERE event_id=? ORDER BY prediction_time DESC,id DESC LIMIT 1",eventId);return rows.isEmpty()?null:rows.getFirst();
    }
    LocalDateTime latestPredictionDataEnd(long eventId) { Timestamp value=jdbc.queryForObject("SELECT MAX(data_end_time) FROM event_prediction_record WHERE event_id=?",Timestamp.class,eventId);return time(value); }

    String insertPrediction(long eventId, LocalDateTime predictionTime, int window, TrendPredictionDecision value, String featuresJson, String reasonsJson, String ruleVersion) {
        long id=ids.nextId();String publicId=PublicIdCodec.encode("EPR",null,id);
        jdbc.update("""
                INSERT INTO event_prediction_record (id,public_id,event_id,prediction_time,prediction_window_hours,trend_direction,escalation_probability,prediction_confidence,current_heat_score,growth_score,cross_platform_score,media_kol_score,negative_growth_score,sensitive_risk_score,feature_snapshot_json,predicted_reasons_json,data_start_time,data_end_time,snapshot_count,data_completeness,insufficient_data_reason,rule_version,model_version,is_simulated,data_version)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,CAST(? AS JSON),CAST(? AS JSON),?,?,?,?,?,?,?,'EXPLAINABLE_RULE_MVP',?,?)
                """,id,publicId,eventId,predictionTime,window,value.direction().name(),value.escalationProbability(),value.confidence(),value.currentHeatScore(),value.growthScore(),value.crossPlatformScore(),value.mediaKolScore(),value.negativeGrowthScore(),value.sensitiveRiskScore(),featuresJson,reasonsJson,value.dataStartTime(),value.dataEndTime(),value.snapshotCount(),value.dataCompleteness(),value.insufficientDataReason(),ruleVersion,value.simulated(),value.dataVersion());
        return publicId;
    }

    List<String> automaticCandidates() {
        return jdbc.queryForList("""
                SELECT event.event_code FROM public_opinion_event event
                WHERE event.status_code <> 'CLOSED' AND EXISTS (
                    SELECT 1 FROM event_content_relation relation JOIN metric_snapshot snapshot ON snapshot.content_id=relation.content_id
                    WHERE relation.event_id=event.id AND snapshot.snapshot_at > COALESCE((SELECT MAX(prediction.data_end_time) FROM event_prediction_record prediction WHERE prediction.event_id=event.id),'1970-01-01')
                ) ORDER BY event.id
                """,String.class);
    }

    void audit(long eventId,String operator,String predictionId) {
        long id=ids.nextId();jdbc.update("INSERT INTO event_operation_log (id,public_id,event_id,operation_type,operation_summary,operator,related_public_id) VALUES (?,?,?,?,?,?,?)",
                id,PublicIdCodec.encode("LOG",null,id),eventId,"TREND_PREDICTION_RECALCULATED","已重新计算传播趋势与烈度预测",operator,predictionId);
    }

    record EventRef(long id,String eventCode,String status,String potentialRiskLevel,boolean simulated,String dataVersion) { }
    record TimeRange(LocalDateTime start,LocalDateTime end) { }
    record ContentSnapshot(long contentId,LocalDateTime publishedAt,long platformId,boolean opinionSimulated,String opinionVersion,String publisherType,long followerCount,
                           LocalDateTime snapshotAt,Long likeCount,Long commentCount,Long shareCount,Long viewCount,boolean snapshotSimulated,String snapshotVersion,String sentiment,boolean mediaReport) { }
    private static LocalDateTime time(Timestamp value){return value==null?null:value.toLocalDateTime();}
    private static Long nullableLong(java.sql.ResultSet rs,String column)throws java.sql.SQLException{long value=rs.getLong(column);return rs.wasNull()?null:value;}
}
