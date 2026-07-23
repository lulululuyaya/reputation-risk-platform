package com.sunflower.reputationrisk.event.adjustment;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.event.risk.EventRiskAssessmentService;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Transactional M8 correction boundary. It moves only primary memberships and never deletes events or risk history. */
@Service
@Profile({"local", "mock-local"})
public class EventAdjustmentService {
    private static final Set<String> EARLY = Set.of("NEW", "ANALYZED", "REVIEW");
    private static final Set<String> HIGH = Set.of("HIGH", "CRITICAL");
    private static final String VERSION = "event-manual-adjustment-mvp-v1";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private final JdbcTemplate jdbc; private final ObjectMapper json; private final DistributedIdGenerator ids;
    private final EventRiskAssessmentService risk; private final LocalAuthorizationPolicy access;

    public EventAdjustmentService(JdbcTemplate jdbc, ObjectMapper json, DistributedIdGenerator ids, EventRiskAssessmentService risk,
                                  ObjectProvider<LocalAuthorizationPolicy> access) {
        this.jdbc=jdbc; this.json=json; this.ids=ids; this.risk=risk; this.access=access.getIfAvailable();
    }

    public List<EventAdjustmentResponse.AllowedAction> allowedActions(String eventCode, LocalUser user) {
        Map<String,Object> event=find(eventCode, false);
        List<String> blockers=blockers(event, user);
        if (!blockers.isEmpty()) {
            String reasonCode = adjustmentDisabledReason(blockers);
            return List.of(new EventAdjustmentResponse.AllowedAction("SPLIT_EVENT", false, reasonCode, List.of("contentCodes", "reason", "expectedVersion", "idempotencyKey")),
                    new EventAdjustmentResponse.AllowedAction("MERGE_EVENT", false, reasonCode, List.of("targetEventCode", "sourceEventCodes", "reason", "expectedVersions", "idempotencyKey")));
        }
        return List.of(new EventAdjustmentResponse.AllowedAction("SPLIT_EVENT", true, null, List.of("contentCodes", "reason", "expectedVersion", "idempotencyKey")),
                new EventAdjustmentResponse.AllowedAction("MERGE_EVENT", true, null, List.of("targetEventCode", "sourceEventCodes", "reason", "expectedVersions", "idempotencyKey")));
    }

    public EventAdjustmentResponse.Preview splitPreview(String eventCode, EventAdjustmentRequest.Split request, LocalUser user) {
        Map<String,Object> event=find(eventCode, false); List<String> reasons=new ArrayList<>(blockers(event,user));
        List<Map<String,Object>> all=members(id(event)); Set<String> selected=new TreeSet<>(request.contentCodes());
        if(selected.isEmpty()) reasons.add("必须至少选择一条关联舆情内容。");
        Set<String> actual=new HashSet<>(); for(Map<String,Object> row:all) actual.add(text(row,"content_code"));
        if(!actual.containsAll(selected)) reasons.add("所选舆情内容不属于当前事件。");
        if(all.size()-selected.size()<1) reasons.add("原事件拆分后必须至少保留一条内容。");
        if(!Objects.equals(version(event),request.expectedVersion())) reasons.add("事件版本已变化，请刷新后重试。");
        Estimate estimate=estimate(selectedMembers(all,selected), event);
        return new EventAdjustmentResponse.Preview(reasons.isEmpty(),List.copyOf(reasons),Map.of(eventCode,(long)all.size()),selected.size(),0,
                List.of(),List.of(),List.of(),estimate.category,estimate.issue,estimate.current,estimate.potential,
                List.of("拆分会重新计算原事件与新事件的代表内容、摘要、分类和风险。", "新事件将进入 REVIEW，等待人工确认。"));
    }

    public EventAdjustmentResponse.Preview mergePreview(EventAdjustmentRequest.Merge request, LocalUser user) {
        validateMergeShape(request); List<String> codes=new ArrayList<>(); codes.add(request.targetEventCode()); codes.addAll(request.sourceEventCodes());
        List<Map<String,Object>> events=lockedEvents(codes, false); List<String> reasons=new ArrayList<>(); Map<String,Long> counts=new TreeMap<>();
        Set<String> seen=new HashSet<>(); Set<String> categories=new TreeSet<>(), issues=new TreeSet<>(), risks=new TreeSet<>(); long total=0;
        for(Map<String,Object> event:events){reasons.addAll(blockers(event,user)); String code=text(event,"event_code"); Integer expected=request.expectedVersions().get(code); if(expected==null||expected!=version(event)) reasons.add(code+" 的事件版本已变化，请刷新后重试。"); List<Map<String,Object>> ms=members(id(event)); counts.put(code,(long)ms.size()); total+=ms.size(); for(Map<String,Object> m:ms) if(!seen.add(text(m,"content_code"))) { }
            add(categories,text(event,"business_topic_code")); add(issues,text(event,"issue_code")); add(risks,text(event,"current_risk_level")); add(risks,text(event,"potential_risk_level")); }
        Map<String,Object> target=events.stream().filter(value->request.targetEventCode().equals(text(value,"event_code"))).findFirst().orElseThrow(()->notFound(request.targetEventCode()));
        Estimate estimate=estimate(flatten(events),target); long duplicates=total-seen.size();
        return new EventAdjustmentResponse.Preview(reasons.isEmpty(),distinct(reasons),counts,seen.size(),duplicates,
                conflicts(categories),conflicts(issues),conflicts(risks),estimate.category,estimate.issue,estimate.current,estimate.potential,
                List.of("来源事件会保留为非活动历史，并显示合并目标。", duplicates>0?"重复关联内容将去重。":"未发现重复关联内容。", "目标事件将进入 REVIEW。"));
    }

    @Transactional
    public EventAdjustmentResponse.Result split(String eventCode, EventAdjustmentRequest.Split request, LocalUser user) {
        EventAdjustmentResponse.Result replay=replay(request.idempotencyKey(),"SPLIT"); if(replay!=null)return replay;
        Map<String,Object> source=find(eventCode,true); require(blockers(source,user)); requireVersion(source,request.expectedVersion());
        List<Map<String,Object>> all=members(id(source)); Set<String> selected=new TreeSet<>(request.contentCodes()); Set<String> actual=new HashSet<>(); all.forEach(row->actual.add(text(row,"content_code")));
        if(selected.isEmpty()) throw new IllegalArgumentException("必须至少选择一条关联舆情内容。"); if(!actual.containsAll(selected))throw new IllegalArgumentException("所选舆情内容不属于当前事件。");
        if(all.size()-selected.size()<1)throw new IllegalArgumentException("原事件拆分后必须至少保留一条内容。");
        List<Map<String,Object>> moving=selectedMembers(all,selected); Snapshot before=snapshot(List.of(source));
        long newId=ids.nextId(); String newCode=PublicIdCodec.encode("EVT",null,newId); Estimate newEstimate=estimate(moving,source);
        jdbc.update("INSERT INTO public_opinion_event (id,event_code,event_title,event_summary,business_topic_code,issue_code,current_risk_level,potential_risk_level,priority_code,status_code,event_start_at,event_end_at,version,is_active,is_simulated) VALUES (?,?,?,?,?,?,?,?,?,'REVIEW',NOW(3),NOW(3),0,1,?)",
                newId,newCode,title(request.newEventTitle(),newEstimate.title),newEstimate.summary,newEstimate.category,newEstimate.issue,newEstimate.current,newEstimate.potential,newEstimate.current,bool(source,"is_simulated"));
        inUpdate("UPDATE event_content_relation SET event_id=?, updated_at=NOW(3) WHERE event_id=? AND relation_type_code='PRIMARY_CONTENT' AND content_id IN ", new Object[]{newId,id(source)},moving,"content_id");
        recompute(source,null,true); recompute(find(newCode,true),request.newEventTitle(),true); appendRisk(id(source)); appendRisk(newId);
        Snapshot after=snapshot(List.of(find(eventCode,false),find(newCode,false))); String record=record("SPLIT",List.of(eventCode),eventCode,List.of(newCode),selected,before,after,request.reason(),user,request.idempotencyKey());
        log(id(source),"EVENT_SPLIT","人工拆分事件",user.userId(),newCode); log(newId,"EVENT_SPLIT","由人工拆分生成",user.userId(),eventCode);
        return new EventAdjustmentResponse.Result(record,"SPLIT",eventCode,List.of(newCode),List.of(eventCode),false);
    }

    @Transactional
    public EventAdjustmentResponse.Result merge(EventAdjustmentRequest.Merge request, LocalUser user) {
        validateMergeShape(request); EventAdjustmentResponse.Result replay=replay(request.idempotencyKey(),"MERGE"); if(replay!=null)return replay;
        List<String> codes=new ArrayList<>(); codes.add(request.targetEventCode()); codes.addAll(request.sourceEventCodes()); List<Map<String,Object>> events=lockedEvents(codes,true);
        if(events.size()!=new HashSet<>(codes).size())throw notFound("事件"); for(Map<String,Object> event:events){require(blockers(event,user)); Integer expected=request.expectedVersions().get(text(event,"event_code")); if(expected==null)throw new IllegalArgumentException("每个事件均需提供 expectedVersion。"); requireVersion(event,expected);}
        Map<String,Object> target=events.stream().filter(row->request.targetEventCode().equals(text(row,"event_code"))).findFirst().orElseThrow(()->notFound(request.targetEventCode())); Snapshot before=snapshot(events);
        Set<String> moved=new TreeSet<>(); for(String sourceCode:request.sourceEventCodes()){Map<String,Object> source=events.stream().filter(row->sourceCode.equals(text(row,"event_code"))).findFirst().orElseThrow(); List<Map<String,Object>> sourceMembers=members(id(source)); sourceMembers.forEach(row->moved.add(text(row,"content_code")));
            jdbc.update("DELETE source_relation FROM event_content_relation source_relation JOIN event_content_relation target_relation ON target_relation.event_id=? AND target_relation.content_id=source_relation.content_id AND target_relation.relation_type_code=source_relation.relation_type_code WHERE source_relation.event_id=? AND source_relation.relation_type_code='PRIMARY_CONTENT'",id(target),id(source));
            jdbc.update("UPDATE event_content_relation SET event_id=?,updated_at=NOW(3) WHERE event_id=? AND relation_type_code='PRIMARY_CONTENT'",id(target),id(source));
            jdbc.update("UPDATE public_opinion_event SET is_active=0, merged_into_event_id=?, version=version+1, updated_at=NOW(3) WHERE id=?",id(target),id(source));
            log(id(source),"EVENT_MERGED","人工合并至 "+request.targetEventCode(),user.userId(),request.targetEventCode()); }
        recompute(target,null,true); appendRisk(id(target)); Snapshot after=snapshot(List.of(find(request.targetEventCode(),false)));
        String record=record("MERGE",request.sourceEventCodes(),request.targetEventCode(),List.of(),moved,before,after,request.reason(),user,request.idempotencyKey()); log(id(target),"EVENT_MERGED","人工合并来源事件",user.userId(),record);
        return new EventAdjustmentResponse.Result(record,"MERGE",request.targetEventCode(),List.of(),List.copyOf(request.sourceEventCodes()),false);
    }

    public List<EventAdjustmentResponse.Record> records(String eventCode) { return jdbc.queryForList("SELECT public_id,operation_type,source_event_codes_json,target_event_code,new_event_codes_json,moved_content_codes_json,reason,operator_user_id,operator_role,operated_at FROM event_adjustment_record WHERE target_event_code=? OR JSON_CONTAINS(source_event_codes_json,JSON_QUOTE(?)) OR JSON_CONTAINS(new_event_codes_json,JSON_QUOTE(?)) ORDER BY operated_at DESC,id DESC",eventCode,eventCode,eventCode).stream().map(row->new EventAdjustmentResponse.Record(text(row,"public_id"),text(row,"operation_type"),strings(row,"source_event_codes_json"),text(row,"target_event_code"),strings(row,"new_event_codes_json"),strings(row,"moved_content_codes_json").size(),text(row,"reason"),text(row,"operator_user_id"),text(row,"operator_role"),time(row,"operated_at"))).toList(); }

    private List<String> blockers(Map<String,Object> event, LocalUser user) { List<String> out=new ArrayList<>(); String code=text(event,"event_code"); if(access!=null&&user!=null&&!access.canViewEvent(user,code))out.add("当前账户无权访问该事件。"); if(user!=null&&!user.hasRole("OPINION_ANALYST")&&!user.hasRole("RISK_REVIEWER"))out.add("仅舆情分析人员或风险复核人员可以执行事件纠正。"); if(!bool(event,"is_active"))out.add("该事件已合并失效。"); if(!EARLY.contains(text(event,"status_code")))out.add("仅 NEW、ANALYZED、REVIEW 状态允许事件纠正。"); if(hasDownstream(id(event)))out.add("事件已有确认路由、工单、知识候选、案例或 SOP，禁止自动迁移下游数据。"); if(user!=null&&user.hasRole("OPINION_ANALYST")&&HIGH.contains(text(event,"current_risk_level")))out.add("高风险或重大风险事件需要风险复核人员执行。"); return out; }
    private String adjustmentDisabledReason(List<String> blockers) { String joined=String.join(" ",blockers); if(joined.contains("无权访问"))return "RESOURCE_ACCESS_DENIED"; if(joined.contains("仅舆情分析人员"))return "ROLE_NOT_PERMITTED"; if(joined.contains("已有确认路由"))return "DOWNSTREAM_DATA_EXISTS"; if(joined.contains("高风险或重大风险"))return "RISK_REVIEW_REQUIRED"; if(joined.contains("状态允许"))return "INVALID_EVENT_STATUS"; if(joined.contains("已合并失效"))return "EVENT_MERGED"; return "EVENT_ADJUSTMENT_NOT_ALLOWED"; }
    private boolean hasDownstream(long eventId) { return count("SELECT COUNT(*) FROM routing_record WHERE event_id=? AND manual_confirmed=1",eventId)>0 || count("SELECT COUNT(*) FROM work_order WHERE event_id=?",eventId)>0 || count("SELECT COUNT(*) FROM knowledge_candidate WHERE event_id=?",eventId)>0 || count("SELECT COUNT(*) FROM case_record WHERE source_event_id=? AND status='PUBLISHED'",eventId)>0; }
    private Map<String,Object> find(String code, boolean lock) { List<Map<String,Object>> rows=jdbc.queryForList("SELECT e.*, COALESCE((SELECT r.current_risk_level FROM event_risk_assessment r WHERE r.event_id=e.id AND r.assessment_status IN ('SUCCESS','PARTIAL') ORDER BY r.assessment_time DESC,r.id DESC LIMIT 1),e.current_risk_level) AS effective_current_risk_level FROM public_opinion_event e WHERE e.event_code=?"+(lock?" FOR UPDATE":""),code); if(rows.isEmpty())throw notFound(code); Map<String,Object> row=rows.getFirst(); row.put("current_risk_level",text(row,"effective_current_risk_level")); return row; }
    private List<Map<String,Object>> lockedEvents(List<String> codes, boolean lock) { List<String> unique=codes.stream().distinct().sorted().toList(); if(unique.isEmpty())return List.of(); String placeholders=String.join(",",Collections.nCopies(unique.size(),"?")); List<Map<String,Object>> rows=jdbc.queryForList("SELECT e.*, COALESCE((SELECT r.current_risk_level FROM event_risk_assessment r WHERE r.event_id=e.id AND r.assessment_status IN ('SUCCESS','PARTIAL') ORDER BY r.assessment_time DESC,r.id DESC LIMIT 1),e.current_risk_level) AS effective_current_risk_level FROM public_opinion_event e WHERE e.event_code IN ("+placeholders+") ORDER BY e.id ASC"+(lock?" FOR UPDATE":""),unique.toArray()); rows.forEach(row->row.put("current_risk_level",text(row,"effective_current_risk_level"))); return rows; }
    private List<Map<String,Object>> members(long eventId) { return jdbc.queryForList("SELECT r.content_id,c.public_id content_code,c.title,c.content_text,c.published_at,COALESCE(a.business_category_code,a.content_category_code) business_category_code,a.issue_code,a.risk_level_code current_risk_level,a.potential_risk_level_code potential_risk_level FROM event_content_relation r JOIN raw_public_opinion c ON c.id=r.content_id LEFT JOIN content_analysis a ON a.id=(SELECT x.id FROM content_analysis x WHERE x.content_id=c.id AND x.analysis_status='SUCCESS' AND x.analysis_key IN ('llm-analysis-v1','rule-analysis-v1') ORDER BY CASE x.analysis_key WHEN 'llm-analysis-v1' THEN 0 ELSE 1 END,x.analyzed_at DESC,x.id DESC LIMIT 1) WHERE r.event_id=? AND r.relation_type_code='PRIMARY_CONTENT' ORDER BY c.published_at,c.id",eventId); }
    private List<Map<String,Object>> selectedMembers(List<Map<String,Object>> all,Set<String> codes){return all.stream().filter(row->codes.contains(text(row,"content_code"))).toList();}
    private List<Map<String,Object>> flatten(List<Map<String,Object>> events){List<Map<String,Object>> result=new ArrayList<>();for(Map<String,Object> event:events)result.addAll(members(id(event)));return result;}
    private void recompute(Map<String,Object> event,String requestedTitle,boolean forceReview){ List<Map<String,Object>> ms=members(id(event)); if(ms.isEmpty())throw new IllegalStateException("事件不能没有核心内容。"); Estimate e=estimate(ms,event); jdbc.update("UPDATE public_opinion_event SET event_title=?,event_summary=?,business_topic_code=?,issue_code=?,current_risk_level=?,potential_risk_level=?,priority_code=?,representative_content_id=?,event_start_at=?,event_end_at=?,status_code=?,version=version+1,updated_at=NOW(3) WHERE id=?",title(requestedTitle,e.title),e.summary,e.category,e.issue,e.current,e.potential,e.current,e.representativeId,e.start,e.end,forceReview?"REVIEW":text(event,"status_code"),id(event)); jdbc.update("UPDATE event_demo_state SET workflow_status='REVIEW' WHERE event_id=?",id(event)); }
    private Estimate estimate(List<Map<String,Object>> ms,Map<String,Object> fallback){ if(ms.isEmpty())return new Estimate(text(fallback,"event_title"),text(fallback,"event_summary"),text(fallback,"business_topic_code"),text(fallback,"issue_code"),text(fallback,"current_risk_level"),text(fallback,"potential_risk_level"),null,null,null); Map<String,Object> representative=ms.getFirst(); String category=first(ms,"business_category_code",text(fallback,"business_topic_code")); String issue=first(ms,"issue_code",text(fallback,"issue_code")); String current=maxRisk(ms,"current_risk_level",text(fallback,"current_risk_level")); String potential=maxRisk(ms,"potential_risk_level",text(fallback,"potential_risk_level")); String title=text(representative,"title"); if(title==null||title.isBlank())title="人工调整舆情事件"; String body=text(representative,"content_text"); String summary=body==null?title:body.replaceAll("\\s+"," ").trim(); if(summary.length()>512)summary=summary.substring(0,512)+"…"; return new Estimate(title,summary,category,issue,current,potential,number(representative,"content_id"),timeValue(representative,"published_at"),lastTime(ms)); }
    private void appendRisk(long eventId){ EventRiskAssessmentService.EventAssessmentExecution execution=risk.assessEvent(eventId,LocalDateTime.now(),false); if(execution.status()==EventRiskAssessmentService.Status.FAILED||execution.status()==EventRiskAssessmentService.Status.SKIPPED)throw new IllegalStateException("风险评估重算失败："+execution.reason()); }
    private String record(String type,List<String> sources,String target,List<String> news,Set<String> moved,Snapshot before,Snapshot after,String reason,LocalUser user,String key){long id=ids.nextId();String publicId=PublicIdCodec.encode("EAR",null,id);String role=user!=null&&user.hasRole("RISK_REVIEWER")?"RISK_REVIEWER":"OPINION_ANALYST"; jdbc.update("INSERT INTO event_adjustment_record (id,public_id,operation_type,source_event_codes_json,target_event_code,new_event_codes_json,moved_content_codes_json,before_summary_json,after_summary_json,reason,operator_user_id,operator_role,idempotency_key,service_version,operated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW(3))",id,publicId,type,write(sources),target,write(news),write(moved),write(before.values),write(after.values),reason.trim(),user==null?"USR-MOCK-UNRESTRICTED":user.userId(),role,key.trim(),VERSION);return publicId; }
    private EventAdjustmentResponse.Result replay(String key,String expectedType){List<Map<String,Object>> rows=jdbc.queryForList("SELECT public_id,operation_type,source_event_codes_json,target_event_code,new_event_codes_json FROM event_adjustment_record WHERE idempotency_key=?",key.trim());if(rows.isEmpty())return null;Map<String,Object> row=rows.getFirst();if(!expectedType.equals(text(row,"operation_type")))throw new EventAdjustmentException(EventAdjustmentException.Kind.CONFLICT,"幂等键已用于其他操作。");return new EventAdjustmentResponse.Result(text(row,"public_id"),expectedType,text(row,"target_event_code"),strings(row,"new_event_codes_json"),strings(row,"source_event_codes_json"),true);}
    private Snapshot snapshot(List<Map<String,Object>> events){Map<String,Object> out=new TreeMap<>();for(Map<String,Object> e:events)out.put(text(e,"event_code"),Map.of("contentCount",members(id(e)).size(),"title",text(e,"event_title"),"businessCategoryCode",text(e,"business_topic_code"),"issueCode",nullable(text(e,"issue_code")),"currentRiskLevel",nullable(text(e,"current_risk_level")),"potentialRiskLevel",nullable(text(e,"potential_risk_level"))));return new Snapshot(out);}
    private void inUpdate(String prefix,Object[] head,List<Map<String,Object>> ms,String column){if(ms.isEmpty())return;String marks=String.join(",",Collections.nCopies(ms.size(),"?"));Object[] args=Arrays.copyOf(head,head.length+ms.size());for(int i=0;i<ms.size();i++)args[head.length+i]=number(ms.get(i),column);jdbc.update(prefix+"("+marks+")",args);}
    private void validateMergeShape(EventAdjustmentRequest.Merge request){if(request.sourceEventCodes().contains(request.targetEventCode()))throw new IllegalArgumentException("目标事件不能包含在来源事件列表中。");if(new HashSet<>(request.sourceEventCodes()).size()!=request.sourceEventCodes().size())throw new IllegalArgumentException("来源事件不能重复。");}
    private void require(List<String> reasons){if(reasons.isEmpty())return;String joined=String.join("；",distinct(reasons));if(joined.contains("无权")||joined.contains("仅舆情")||joined.contains("需要风险"))throw new EventAdjustmentException(EventAdjustmentException.Kind.FORBIDDEN,joined);throw new EventAdjustmentException(EventAdjustmentException.Kind.CONFLICT,joined);}
    private void requireVersion(Map<String,Object> event,int expected){if(version(event)!=expected)throw new EventAdjustmentException(EventAdjustmentException.Kind.CONFLICT,"事件版本已变化，请刷新后重试。");}
    private EventAdjustmentException notFound(String code){return new EventAdjustmentException(EventAdjustmentException.Kind.NOT_FOUND,"未找到事件："+code);}
    private long count(String sql,Object... args){Long value=jdbc.queryForObject(sql,Long.class,args);return value==null?0:value;} private long id(Map<String,Object> row){return number(row,"id");} private long number(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();} private int version(Map<String,Object> row){return ((Number)row.get("version")).intValue();} private boolean bool(Map<String,Object> row,String key){Object v=row.get(key);return v instanceof Boolean b?b:v instanceof Number n&&n.intValue()!=0;} private String text(Map<String,Object> row,String key){Object v=row.get(key);return v==null?null:String.valueOf(v);} private void add(Set<String> values,String value){if(value!=null&&!value.isBlank())values.add(value);} private List<String> conflicts(Set<String> values){return values.size()<2?List.of():List.copyOf(values);} private List<String> distinct(List<String> values){return values.stream().filter(Objects::nonNull).distinct().toList();} private String first(List<Map<String,Object>> rows,String key,String fallback){for(Map<String,Object> r:rows){String value=text(r,key);if(value!=null&&!value.isBlank())return value;}return fallback;} private String maxRisk(List<Map<String,Object>> rows,String key,String fallback){String best=fallback;for(Map<String,Object> r:rows){String value=text(r,key);if(value!=null&&(best==null||rank(value)>rank(best)))best=value;}return best==null?"LOW":best;} private int rank(String value){return List.of("LOW","MEDIUM","HIGH","CRITICAL").indexOf(value);} private String title(String requested,String fallback){return requested==null||requested.isBlank()?fallback:requested.trim();} private Object nullable(Object value){return value==null?"":value;} private String write(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new IllegalStateException("调整审计序列化失败",e);}} private List<String> strings(Map<String,Object> row,String key){try{return json.readValue(text(row,key),new TypeReference<List<String>>(){});}catch(Exception e){throw new IllegalStateException("调整审计内容损坏",e);}} private String time(Map<String,Object> row,String key){return timeValue(row,key)==null?null:timeValue(row,key).atOffset(ZoneOffset.ofHours(8)).format(TIME);} private LocalDateTime timeValue(Map<String,Object> row,String key){Object v=row.get(key);return v instanceof java.sql.Timestamp t?t.toLocalDateTime():v instanceof LocalDateTime t?t:null;} private LocalDateTime lastTime(List<Map<String,Object>> rows){return timeValue(rows.getLast(),"published_at");}
    private void log(long eventId,String type,String summary,String operator,String related){long id=ids.nextId();jdbc.update("INSERT INTO event_operation_log (id,public_id,event_id,operation_type,operation_summary,operator,related_public_id) VALUES (?,?,?,?,?,?,?)",id,PublicIdCodec.encode("LOG",null,id),eventId,type,summary,operator,related);}
    private record Estimate(String title,String summary,String category,String issue,String current,String potential,Long representativeId,LocalDateTime start,LocalDateTime end){} private record Snapshot(Map<String,Object> values){}
}
