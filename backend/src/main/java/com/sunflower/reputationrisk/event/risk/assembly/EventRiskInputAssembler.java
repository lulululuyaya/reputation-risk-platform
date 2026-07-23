package com.sunflower.reputationrisk.event.risk.assembly;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

/** Read-only M4-B3 boundary. It never reads Ground Truth or performs aggregation. */
@Component
@Profile({"local", "mock-local"})
public class EventRiskInputAssembler {
    private final JdbcTemplate jdbc; private final ObjectMapper json;
    public EventRiskInputAssembler(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc = jdbc; this.json = json; }

    public Assembly assemble(long eventId, LocalDateTime assessmentTime) {
        List<Map<String,Object>> header = jdbc.queryForList("SELECT id, aggregation_key, aggregation_fingerprint FROM public_opinion_event WHERE id = ?", eventId);
        if (header.isEmpty()) return Assembly.notFound(eventId);
        Map<String,Object> event = header.getFirst(); List<PrimaryContentMember> members = members(eventId, assessmentTime);
        if (members.isEmpty()) return Assembly.noPrimary(eventId);
        Set<Long> contentIds = members.stream().map(PrimaryContentMember::contentId).collect(java.util.stream.Collectors.toCollection(TreeSet::new));
        return Assembly.ready(new EventRiskAssessmentInput(eventId, assessmentTime, "event-risk-baseline-v1", "event-risk-rule-v1",
                text(event,"aggregation_key"), text(event,"aggregation_fingerprint"), members, analyses(contentIds, assessmentTime),
                metrics(contentIds, assessmentTime), propagations(contentIds, assessmentTime), true));
    }
    public List<Long> eligibleEventIds(int batchSize) {
        if (batchSize < 1 || batchSize > 500) throw new IllegalArgumentException("batchSize must be between 1 and 500");
        return jdbc.queryForList("SELECT event.id FROM public_opinion_event event WHERE EXISTS (SELECT 1 FROM event_content_relation relation WHERE relation.event_id=event.id AND relation.relation_type_code='PRIMARY_CONTENT') ORDER BY event.id ASC LIMIT ?", Long.class, batchSize);
    }
    private List<PrimaryContentMember> members(long eventId, LocalDateTime time) {
        return jdbc.queryForList("SELECT relation.id AS relation_id, content.id AS content_id, platform.platform_code, content.published_at, relation.related_at, "
                        + "account.id AS publisher_id, account.follower_count, account.publisher_type_code, account.verified, account.updated_at AS publisher_recorded_at "
                        + "FROM event_content_relation relation JOIN raw_public_opinion content ON content.id = relation.content_id "
                        + "JOIN source_platform platform ON platform.id = content.platform_id "
                        + "LEFT JOIN publisher_account account ON account.id = content.publisher_id AND account.updated_at <= ? "
                        + "WHERE relation.event_id = ? AND relation.relation_type_code = 'PRIMARY_CONTENT' AND relation.related_at <= ? AND content.published_at <= ? "
                        + "ORDER BY content.id ASC, relation.id ASC", time, eventId, time, time).stream().map(row -> {
                    Long publisherId = number(row,"publisher_id"); PublisherInput publisher = publisherId == null ? null : new PublisherInput(publisherId, number(row,"follower_count"), text(row,"publisher_type_code"), bool(row,"verified"), time(row,"publisher_recorded_at"));
                    return new PrimaryContentMember(number(row,"relation_id"), number(row,"content_id"), text(row,"platform_code"), time(row,"published_at"), time(row,"related_at"), publisher);
                }).toList();
    }
    private List<ContentAnalysisCandidate> analyses(Set<Long> ids, LocalDateTime time) {
        SqlIn in = SqlIn.of(ids); List<Object> arguments = new ArrayList<>(); arguments.addAll(List.of("llm-analysis-v1", "rule-analysis-v1", time)); arguments.addAll(in.values());
        return jdbc.queryForList("SELECT id, content_id, analysis_key, analysis_status, analyzed_at, current_risk_score, risk_level_code, confidence, sentiment_code, "
                        + "is_media_report, JSON_UNQUOTE(JSON_EXTRACT(result_json, '$.riskTypeCodes')) AS risk_type_codes, "
                        + "COALESCE(JSON_LENGTH(JSON_EXTRACT(result_json, '$.evidence')), 0) > 0 AS has_evidence, "
                        + "SHA2(COALESCE(CAST(result_json AS CHAR), ''), 256) AS result_json_sha256 FROM content_analysis "
                        + "WHERE analysis_key IN (?, ?) AND analysis_status = 'SUCCESS' AND analyzed_at <= ? AND content_id IN (" + in.placeholders() + ") "
                        + "ORDER BY content_id ASC, analysis_key ASC, analyzed_at ASC, id ASC", arguments.toArray()).stream().map(row -> new ContentAnalysisCandidate(number(row,"id"), number(row,"content_id"), text(row,"analysis_key"), text(row,"analysis_status"), time(row,"analyzed_at"), decimal(row,"current_risk_score"), text(row,"risk_level_code"), decimal(row,"confidence"), riskTypes(text(row,"risk_type_codes")), text(row,"sentiment_code"), bool(row,"has_evidence"), bool(row,"is_media_report"), text(row,"result_json_sha256"))).toList();
    }
    private List<MetricSnapshotInput> metrics(Set<Long> ids, LocalDateTime time) {
        SqlIn in=SqlIn.of(ids); List<Object> args=new ArrayList<>();args.add(time);args.addAll(in.values());
        return jdbc.queryForList("SELECT id, content_id, snapshot_at, like_count, favorite_count, comment_count, repost_count, share_count FROM metric_snapshot WHERE snapshot_at <= ? AND content_id IN ("+in.placeholders()+") ORDER BY content_id ASC, snapshot_at ASC, id ASC",args.toArray()).stream().map(row->new MetricSnapshotInput(number(row,"id"),number(row,"content_id"),time(row,"snapshot_at"),number(row,"like_count"),number(row,"favorite_count"),number(row,"comment_count"),number(row,"repost_count"),number(row,"share_count"))).toList();
    }
    private List<PropagationRelationInput> propagations(Set<Long> ids, LocalDateTime time) {
        SqlIn in=SqlIn.of(ids); List<Object> args=new ArrayList<>();args.add(time);args.addAll(in.values());args.addAll(in.values());
        return jdbc.queryForList("SELECT id, source_content_id, target_content_id, relation_type_code, related_at FROM content_propagation_relation WHERE related_at <= ? AND (source_content_id IN ("+in.placeholders()+") OR target_content_id IN ("+in.placeholders()+")) ORDER BY related_at ASC, id ASC",args.toArray()).stream().map(row->new PropagationRelationInput(number(row,"id"),number(row,"source_content_id"),number(row,"target_content_id"),text(row,"relation_type_code"),time(row,"related_at"))).toList();
    }
    private Set<String> riskTypes(String raw) { if(raw==null||raw.isBlank())return Set.of();try{return new TreeSet<>(json.readValue(raw,new TypeReference<List<String>>(){}));}catch(Exception e){throw new IllegalStateException("invalid persisted riskTypeCodes JSON",e);} }
    private static LocalDateTime time(Map<String,Object> row,String key){Object value=row.get(key);if(value instanceof Timestamp t)return t.toLocalDateTime();if(value instanceof LocalDateTime t)return t;if(value==null)return null;throw new IllegalStateException("expected timestamp for "+key);}
    private static Long number(Map<String,Object> row,String key){Object value=row.get(key);return value==null?null:((Number)value).longValue();}
    private static BigDecimal decimal(Map<String,Object> row,String key){Object value=row.get(key);return value==null?null:value instanceof BigDecimal n?n:new BigDecimal(value.toString());}
    private static boolean bool(Map<String,Object> row,String key){Object value=row.get(key);return value instanceof Boolean b?b:value instanceof Number n&&n.intValue()!=0;}
    private static String text(Map<String,Object> row,String key){Object value=row.get(key);return value==null?null:String.valueOf(value);}
    private record SqlIn(List<Long> values,String placeholders){static SqlIn of(Set<Long> values){List<Long> sorted=values.stream().sorted().toList();if(sorted.isEmpty())throw new IllegalArgumentException("content ids required");return new SqlIn(sorted,String.join(",",Collections.nCopies(sorted.size(),"?")));}}
    public record Assembly(Status status,long eventId,EventRiskAssessmentInput input,String reason){public static Assembly ready(EventRiskAssessmentInput input){return new Assembly(Status.READY,input.eventId(),input,null);}public static Assembly notFound(long id){return new Assembly(Status.NOT_FOUND,id,null,"EVENT_NOT_FOUND");}public static Assembly noPrimary(long id){return new Assembly(Status.NO_PRIMARY_CONTENT,id,null,"NO_PRIMARY_CONTENT");}}
    public enum Status { READY, NOT_FOUND, NO_PRIMARY_CONTENT }
}
