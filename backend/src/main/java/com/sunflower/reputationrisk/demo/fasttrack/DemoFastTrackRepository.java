package com.sunflower.reputationrisk.demo.fasttrack;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.sql.Timestamp;

@Repository
@Profile({"local","mock-local"})
public class DemoFastTrackRepository {
    private final JdbcTemplate jdbc;
    public DemoFastTrackRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public List<Map<String,Object>> workOrders(List<String> statuses,String priority,String department,String eventCode,String keyword,String createdFrom,String createdTo,String order,int size,long offset) { Filters filters=workOrderFilters(statuses,priority,department,eventCode,keyword,createdFrom,createdTo); List<Object> args=new ArrayList<>(filters.args());args.add(size);args.add(offset); return many(("""
        SELECT wo.id,wo.public_id,evt.event_code,evt.event_title,wo.title,wo.status,wo.priority,wo.primary_department,wo.assignee,
               wo.created_at,wo.accepted_at,wo.completed_at,wo.updated_at,
               (SELECT log.created_at FROM event_operation_log log WHERE log.event_id=wo.event_id AND log.related_public_id=wo.public_id AND log.operation_type='EVENT_PROCESSING' ORDER BY log.created_at DESC,log.id DESC LIMIT 1) started_at,
               (SELECT feedback.handling_result FROM handling_feedback feedback WHERE feedback.work_order_id=wo.id ORDER BY feedback.created_at DESC,feedback.id DESC LIMIT 1) latest_handling_result
        FROM work_order wo JOIN public_opinion_event evt ON evt.id=wo.event_id
        """+filters.where()+" ORDER BY "+order+" LIMIT ? OFFSET ?"),args.toArray()); }
    public long workOrderCount(List<String> statuses,String priority,String department,String eventCode,String keyword,String createdFrom,String createdTo) { Filters filters=workOrderFilters(statuses,priority,department,eventCode,keyword,createdFrom,createdTo); Long value=jdbc.queryForObject("SELECT COUNT(*) FROM work_order wo JOIN public_opinion_event evt ON evt.id=wo.event_id "+filters.where(),Long.class,filters.args().toArray());return value==null?0:value; }
    public Map<String,Object> workOrder(String id) { return one("""
        SELECT wo.id,wo.public_id,wo.event_id,evt.event_code,evt.event_title,evt.event_summary,wo.title,wo.status,wo.priority,wo.primary_department,wo.assignee,wo.handling_requirement,wo.created_at,wo.accepted_at,wo.completed_at,wo.updated_at
        FROM work_order wo JOIN public_opinion_event evt ON evt.id=wo.event_id WHERE wo.public_id=?""",id); }
    public Map<String,Object> workOrderById(long id) { return one("SELECT public_id,title,status,primary_department,assignee,handling_requirement,created_at,completed_at,updated_at FROM work_order WHERE id=?", id); }
    public List<Map<String,Object>> feedback(long workOrderId) { return many("SELECT public_id,handling_result,action_taken,customer_contact_result,public_response_status,feedback_operator,created_at FROM handling_feedback WHERE work_order_id=? ORDER BY created_at DESC,id DESC",workOrderId); }
    public List<Map<String,Object>> cancellations(long workOrderId) { return many("SELECT public_id,reason_code,reason_detail,request_status,requester,requested_at,decision_operator,decision_comment,decided_at FROM work_order_cancellation_request WHERE work_order_id=? ORDER BY requested_at DESC,id DESC",workOrderId); }
    public List<Map<String,Object>> workOrderTimeline(long eventId,String workOrderId) { return many("""
        SELECT public_id,operation_type,operation_summary,operator,related_public_id,created_at
        FROM event_operation_log
        WHERE event_id=? AND (
            related_public_id=?
            OR related_public_id IN (
                SELECT feedback.public_id
                FROM handling_feedback feedback
                JOIN work_order work ON work.id=feedback.work_order_id
                WHERE work.public_id=?
            )
            OR related_public_id IN (
                SELECT cancel.public_id
                FROM work_order_cancellation_request cancel
                JOIN work_order work ON work.id=cancel.work_order_id
                WHERE work.public_id=?
            )
        )
        ORDER BY created_at DESC,id DESC""",eventId,workOrderId,workOrderId,workOrderId); }
    public List<Map<String,Object>> workflowSummaries() { return many("""
        SELECT evt.event_code,COALESCE(state.workflow_status,evt.status_code) workflow_status,
               review.public_id review_id,route.public_id routing_id,route.final_primary_department,work.public_id work_order_id,work.status work_order_status,
               EXISTS(SELECT 1 FROM observation_record obs WHERE obs.event_id=evt.id AND obs.decision='CONTINUE_OBSERVING') observing,
               EXISTS(SELECT 1 FROM knowledge_candidate kc WHERE kc.event_id=evt.id) has_knowledge_candidate
        FROM public_opinion_event evt
        LEFT JOIN event_demo_state state ON state.event_id=evt.id
        LEFT JOIN event_manual_review review ON review.id=(SELECT r.id FROM event_manual_review r WHERE r.event_id=evt.id ORDER BY r.reviewed_at DESC,r.id DESC LIMIT 1)
        LEFT JOIN routing_record route ON route.id=(SELECT rr.id FROM routing_record rr WHERE rr.event_id=evt.id ORDER BY rr.created_at DESC,rr.id DESC LIMIT 1)
        LEFT JOIN work_order work ON work.id=(SELECT wo.id FROM work_order wo WHERE wo.event_id=evt.id ORDER BY wo.created_at DESC,wo.id DESC LIMIT 1)
        ORDER BY evt.event_code"""); }
    public List<Map<String,Object>> workflowSummaries(String department) { return many("""
        SELECT evt.event_code,COALESCE(state.workflow_status,evt.status_code) workflow_status,
               review.public_id review_id,route.public_id routing_id,route.final_primary_department,work.public_id work_order_id,work.status work_order_status,
               EXISTS(SELECT 1 FROM observation_record obs WHERE obs.event_id=evt.id AND obs.decision='CONTINUE_OBSERVING') observing,
               EXISTS(SELECT 1 FROM knowledge_candidate kc WHERE kc.event_id=evt.id) has_knowledge_candidate
        FROM public_opinion_event evt
        LEFT JOIN event_demo_state state ON state.event_id=evt.id
        LEFT JOIN event_manual_review review ON review.id=(SELECT r.id FROM event_manual_review r WHERE r.event_id=evt.id ORDER BY r.reviewed_at DESC,r.id DESC LIMIT 1)
        LEFT JOIN routing_record route ON route.id=(SELECT rr.id FROM routing_record rr WHERE rr.event_id=evt.id ORDER BY rr.created_at DESC,rr.id DESC LIMIT 1)
        LEFT JOIN work_order work ON work.id=(SELECT wo.id FROM work_order wo WHERE wo.event_id=evt.id ORDER BY wo.created_at DESC,wo.id DESC LIMIT 1)
        WHERE EXISTS (SELECT 1 FROM work_order wo WHERE wo.event_id=evt.id AND wo.primary_department=?)
           OR EXISTS (SELECT 1 FROM routing_record rr WHERE rr.event_id=evt.id AND (rr.final_primary_department=? OR JSON_CONTAINS(rr.final_assist_departments_json, JSON_QUOTE(?))))
        ORDER BY evt.event_code""",department,department,department); }
    public List<String> enabledDepartments() { return jdbc.queryForList("SELECT department_code FROM demo_department WHERE enabled=1 ORDER BY department_code", String.class); }
    public List<Map<String,Object>> managementEvents(List<String> departments) {
        String scope = departments == null ? "" : " WHERE EXISTS (SELECT 1 FROM work_order scoped_work WHERE scoped_work.event_id=evt.id AND scoped_work.primary_department IN (" + placeholders(departments.size()) + ")) OR EXISTS (SELECT 1 FROM routing_record scoped_route WHERE scoped_route.event_id=evt.id AND (scoped_route.final_primary_department IN (" + placeholders(departments.size()) + ") OR " + jsonContainsAny("scoped_route.final_assist_departments_json", departments.size()) + "))";
        List<Object> args = departments == null ? List.of() : scopeArgs(departments);
        return many("""
                SELECT evt.event_code,evt.event_title,evt.business_topic_code,COALESCE(risk.current_risk_level,evt.current_risk_level) current_risk_level,
                       COALESCE(risk.potential_risk_level,evt.potential_risk_level) potential_risk_level,
                       COALESCE(state.workflow_status,evt.status_code) workflow_status,
                       route.final_primary_department,department.department_name,evt.updated_at,
                       EXISTS(SELECT 1 FROM work_order wo WHERE wo.event_id=evt.id) has_work_order
                FROM public_opinion_event evt
                LEFT JOIN event_risk_assessment risk ON risk.id=(SELECT latest.id FROM event_risk_assessment latest WHERE latest.event_id=evt.id AND latest.assessment_key='event-risk-baseline-v1' AND latest.assessment_status IN ('SUCCESS','PARTIAL') ORDER BY latest.assessment_time DESC,latest.id DESC LIMIT 1)
                LEFT JOIN event_demo_state state ON state.event_id=evt.id
                LEFT JOIN routing_record route ON route.id=(SELECT rr.id FROM routing_record rr WHERE rr.event_id=evt.id ORDER BY rr.created_at DESC,rr.id DESC LIMIT 1)
                LEFT JOIN demo_department department ON department.department_code=route.final_primary_department
                """ + scope + " ORDER BY evt.updated_at DESC,evt.id DESC", args.toArray());
    }
    public List<Map<String,Object>> managementWorkOrders(List<String> departments) {
        String scope = departments == null ? "" : " WHERE wo.primary_department IN (" + placeholders(departments.size()) + ")";
        return many("""
                SELECT wo.public_id work_order_public_id,wo.title,evt.event_code event_public_id,evt.event_title,
                       evt.current_risk_level risk_level,wo.status status_code,wo.primary_department,department.department_name,
                       wo.assignee,wo.updated_at,wo.created_at,wo.completed_at,wo.priority
                FROM work_order wo JOIN public_opinion_event evt ON evt.id=wo.event_id
                LEFT JOIN demo_department department ON department.department_code=wo.primary_department
                """ + scope + " ORDER BY wo.updated_at DESC,wo.id DESC", departments == null ? new Object[0] : departments.toArray());
    }
    public List<Map<String,Object>> managementPlatformCounts(List<String> departments) {
        String scope = departments == null ? "" : " WHERE EXISTS (SELECT 1 FROM work_order scoped_work WHERE scoped_work.event_id=evt.id AND scoped_work.primary_department IN (" + placeholders(departments.size()) + ")) OR EXISTS (SELECT 1 FROM routing_record scoped_route WHERE scoped_route.event_id=evt.id AND (scoped_route.final_primary_department IN (" + placeholders(departments.size()) + ") OR " + jsonContainsAny("scoped_route.final_assist_departments_json", departments.size()) + "))";
        return many("SELECT platform.platform_code code,COUNT(DISTINCT evt.id) total FROM public_opinion_event evt JOIN event_content_relation relation ON relation.event_id=evt.id AND relation.relation_type_code='PRIMARY_CONTENT' JOIN raw_public_opinion opinion ON opinion.id=relation.content_id JOIN source_platform platform ON platform.id=opinion.platform_id " + scope + " GROUP BY platform.platform_code ORDER BY total DESC", departments == null ? new Object[0] : scopeArgs(departments).toArray());
    }
    public long count(String sql,Object... values) { Long value=jdbc.queryForObject(sql,Long.class,values);return value==null?0:value; }
    public List<Map<String,Object>> recentEvents() { return many("SELECT event.event_code,event.event_title,COALESCE(risk.current_risk_level,event.current_risk_level) current_risk_level,COALESCE(risk.potential_risk_level,event.potential_risk_level) potential_risk_level,CASE WHEN risk.id IS NULL THEN 'AGGREGATION_SUMMARY' ELSE 'FORMAL_M4' END risk_assessment_source,event.status_code,event.updated_at FROM public_opinion_event event LEFT JOIN event_risk_assessment risk ON risk.id=(SELECT latest.id FROM event_risk_assessment latest WHERE latest.event_id=event.id AND latest.assessment_key='event-risk-baseline-v1' AND latest.assessment_status IN ('SUCCESS','PARTIAL') ORDER BY latest.assessment_time DESC,latest.id DESC LIMIT 1) ORDER BY event.updated_at DESC,event.id DESC LIMIT 5"); }
    public List<Map<String,Object>> recentWorkOrders() { return many("SELECT public_id,title,status,priority,created_at FROM work_order ORDER BY created_at DESC,id DESC LIMIT 5"); }
    public List<Map<String,Object>> recentEvents(String department) { return many("SELECT event.event_code,event.event_title,COALESCE(risk.current_risk_level,event.current_risk_level) current_risk_level,COALESCE(risk.potential_risk_level,event.potential_risk_level) potential_risk_level,CASE WHEN risk.id IS NULL THEN 'AGGREGATION_SUMMARY' ELSE 'FORMAL_M4' END risk_assessment_source,event.status_code,event.updated_at FROM public_opinion_event event LEFT JOIN event_risk_assessment risk ON risk.id=(SELECT latest.id FROM event_risk_assessment latest WHERE latest.event_id=event.id AND latest.assessment_key='event-risk-baseline-v1' AND latest.assessment_status IN ('SUCCESS','PARTIAL') ORDER BY latest.assessment_time DESC,latest.id DESC LIMIT 1) WHERE EXISTS (SELECT 1 FROM work_order work WHERE work.event_id=event.id AND work.primary_department=?) OR EXISTS (SELECT 1 FROM routing_record route WHERE route.event_id=event.id AND (route.final_primary_department=? OR JSON_CONTAINS(route.final_assist_departments_json, JSON_QUOTE(?)))) ORDER BY event.updated_at DESC,event.id DESC LIMIT 5",department,department,department); }
    public List<Map<String,Object>> recentWorkOrders(String department) { return many("SELECT public_id,title,status,priority,created_at FROM work_order WHERE primary_department=? ORDER BY created_at DESC,id DESC LIMIT 5",department); }
    public Map<String,Object> event(String code) { return one("SELECT id,event_code,event_title,event_summary,business_topic_code,issue_code,current_risk_level,potential_risk_level FROM public_opinion_event WHERE event_code=?",code); }
    public Map<String,Object> latestRouting(long eventId) { return one("SELECT public_id,issue_code,final_primary_department,final_assist_departments_json,route_reasons_json,created_at FROM routing_record WHERE event_id=? ORDER BY created_at DESC,id DESC LIMIT 1",eventId); }
    public Map<String,Object> latestReview(long eventId) { return one("SELECT public_id,manual_current_risk_level,manual_potential_risk_level,review_decision,review_comment,reviewer,reviewed_at FROM event_manual_review WHERE event_id=? ORDER BY reviewed_at DESC,id DESC LIMIT 1",eventId); }
    public List<Map<String,Object>> primaryContent(long eventId) { return many("""
        SELECT opinion.public_id,opinion.title,LEFT(opinion.content_text,512) text_summary,platform.platform_code,opinion.published_at
        FROM event_content_relation relation JOIN raw_public_opinion opinion ON opinion.id=relation.content_id JOIN source_platform platform ON platform.id=opinion.platform_id
        WHERE relation.event_id=? AND relation.relation_type_code='PRIMARY_CONTENT' ORDER BY opinion.published_at,opinion.id""",eventId); }
    public List<Map<String,Object>> eventTimeline(long eventId) { return many("SELECT public_id,operation_type,operation_summary,operator,related_public_id,created_at FROM event_operation_log WHERE event_id=? ORDER BY created_at DESC,id DESC",eventId); }
    public List<Map<String,Object>> observations(long eventId) { return many("SELECT public_id,observation_status,observation_comment,decision,created_at FROM observation_record WHERE event_id=? ORDER BY created_at DESC,id DESC",eventId); }
    public Map<String,Object> workOrderByEventAndPublicId(long eventId,String id) { return one("SELECT id,public_id,title,status,primary_department,handling_requirement,created_at,completed_at FROM work_order WHERE event_id=? AND public_id=?",eventId,id); }
    public Map<String,Object> latestCompletedWorkOrder(long eventId) { return one("SELECT id,public_id,title,status,primary_department,handling_requirement,created_at,completed_at FROM work_order WHERE event_id=? AND status='COMPLETED' ORDER BY completed_at DESC,id DESC LIMIT 1",eventId); }
    public Map<String,Long> groupedCounts(String sql,Object... args) { Map<String,Long> result=new LinkedHashMap<>();for(Map<String,Object> row:many(sql,args)) result.put(String.valueOf(row.get("code")),((Number)row.get("total")).longValue());return result; }
    public void insertKnowledge(long id,String publicId,long eventId,Long workOrderId,String type,String title,String category,String issue,String current,String potential,String primary,String assist,String content,String source,java.math.BigDecimal score,String reasons,String status,String creator) {
        jdbc.update("INSERT INTO knowledge_candidate (id,public_id,event_id,work_order_id,candidate_type,title,business_category_code,issue_code,current_risk_level,potential_risk_level,primary_department_code,assist_departments_json,candidate_content_json,source_summary_json,knowledge_value_score,knowledge_value_reasons_json,status,created_by) VALUES (?,?,?,?,?,?,?,?,?,?,?,CAST(? AS JSON),CAST(? AS JSON),CAST(? AS JSON),?,CAST(? AS JSON),?,?)",id,publicId,eventId,workOrderId,type,title,category,issue,current,potential,primary,assist,content,source,score,reasons,status,creator); }
    public Map<String,Object> existingKnowledge(long eventId, Long workOrderId, String type) {
        return workOrderId == null ? one("SELECT public_id FROM knowledge_candidate WHERE event_id=? AND work_order_id IS NULL AND candidate_type=? ORDER BY id ASC LIMIT 1", eventId, type) : one("SELECT public_id FROM knowledge_candidate WHERE event_id=? AND work_order_id=? AND candidate_type=? ORDER BY id ASC LIMIT 1", eventId, workOrderId, type);
    }
    public List<Map<String,Object>> knowledge(String type,String status,String category,String department,String keyword,int size,long offset) { return many("""
        SELECT kc.public_id,kc.candidate_type,kc.title,kc.business_category_code,kc.issue_code,kc.current_risk_level,kc.potential_risk_level,kc.primary_department_code,kc.status,kc.created_by,kc.created_at,evt.event_code,wo.public_id work_order_public_id
        FROM knowledge_candidate kc JOIN public_opinion_event evt ON evt.id=kc.event_id LEFT JOIN work_order wo ON wo.id=kc.work_order_id
        WHERE (? IS NULL OR kc.candidate_type=?) AND (? IS NULL OR kc.status=?) AND (? IS NULL OR kc.business_category_code=?) AND (? IS NULL OR kc.primary_department_code=?) AND (? IS NULL OR kc.title LIKE CONCAT('%',?,'%'))
        ORDER BY kc.created_at DESC,kc.id DESC LIMIT ? OFFSET ?""",type,type,status,status,category,category,department,department,keyword,keyword,size,offset); }
    public long knowledgeCount(String type,String status,String category,String department,String keyword) { Long value=jdbc.queryForObject("""
        SELECT COUNT(*) FROM knowledge_candidate kc WHERE (? IS NULL OR kc.candidate_type=?) AND (? IS NULL OR kc.status=?) AND (? IS NULL OR kc.business_category_code=?) AND (? IS NULL OR kc.primary_department_code=?) AND (? IS NULL OR kc.title LIKE CONCAT('%',?,'%'))""",Long.class,type,type,status,status,category,category,department,department,keyword,keyword);return value==null?0:value; }
    public Map<String,Object> knowledgeOne(String id) { return one("""
        SELECT kc.*,evt.event_code,evt.event_title,wo.public_id work_order_public_id FROM knowledge_candidate kc JOIN public_opinion_event evt ON evt.id=kc.event_id LEFT JOIN work_order wo ON wo.id=kc.work_order_id WHERE kc.public_id=?""",id); }
    private Map<String,Object> one(String sql,Object... args){List<Map<String,Object>> all=many(sql,args);return all.isEmpty()?null:all.getFirst();}
    private List<Map<String,Object>> many(String sql,Object... args){return jdbc.query(sql,(rs,row)->{Map<String,Object> map=new LinkedHashMap<>();for(int i=1;i<=rs.getMetaData().getColumnCount();i++)map.put(rs.getMetaData().getColumnLabel(i),rs.getObject(i));return map;},args);}
    private Filters workOrderFilters(List<String> statuses,String priority,String department,String eventCode,String keyword,String createdFrom,String createdTo){StringBuilder where=new StringBuilder(" WHERE 1=1");List<Object> args=new ArrayList<>();if(statuses!=null&&!statuses.isEmpty()){where.append(" AND wo.status IN (").append(String.join(",",java.util.Collections.nCopies(statuses.size(),"?"))).append(")");args.addAll(statuses);}if(priority!=null){where.append(" AND wo.priority=?");args.add(priority);}if(department!=null){where.append(" AND wo.primary_department=?");args.add(department);}if(eventCode!=null){where.append(" AND evt.event_code=?");args.add(eventCode);}if(keyword!=null){where.append(" AND (wo.title LIKE CONCAT('%',?,'%') OR evt.event_title LIKE CONCAT('%',?,'%'))");args.add(keyword);args.add(keyword);}if(createdFrom!=null){where.append(" AND wo.created_at>=?");args.add(timestamp(createdFrom));}if(createdTo!=null){where.append(" AND wo.created_at<=?");args.add(timestamp(createdTo));}return new Filters(where.toString(),args);}
    private Timestamp timestamp(String value){try{return Timestamp.valueOf(value.replace('T',' ').replace("Z","").replaceFirst("([+-]\\d{2}:\\d{2})$","").trim());}catch(IllegalArgumentException ex){throw new IllegalArgumentException("createdFrom/createdTo 必须是本地日期时间",ex);}}
    private record Filters(String where,List<Object> args) {}
    private String placeholders(int size) { return String.join(",", java.util.Collections.nCopies(size, "?")); }
    private String jsonContainsAny(String column, int size) { return "(" + String.join(" OR ", java.util.Collections.nCopies(size, "JSON_CONTAINS(" + column + ", JSON_QUOTE(?))")) + ")"; }
    private List<Object> scopeArgs(List<String> departments) { List<Object> args = new ArrayList<>(); args.addAll(departments); args.addAll(departments); args.addAll(departments); return args; }
}
