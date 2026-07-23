package com.sunflower.reputationrisk.demo.workflow;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small persistence boundary for the additive Fast Track workflow tables. */
@Repository
@Profile({"local", "mock-local"})
public class DemoWorkflowRepository {
    private final JdbcTemplate jdbc;
    public DemoWorkflowRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Map<String, Object> event(String eventCode) { return one("""
        SELECT id,event_code,event_title,issue_code,current_risk_level,potential_risk_level,status_code
        FROM public_opinion_event WHERE event_code=?""", eventCode); }
    public Map<String, Object> risk(long eventId) { return one("""
        SELECT current_risk_level,potential_risk_level,confidence,assessment_status,assessment_key,rule_version,assessment_time
        FROM event_risk_assessment WHERE event_id=? AND assessment_status IN ('SUCCESS','PARTIAL')
        ORDER BY assessment_time DESC,id DESC LIMIT 1""", eventId); }
    public Map<String, Object> review(long eventId) { return one("""
        SELECT public_id,model_current_risk_level,model_potential_risk_level,manual_current_risk_level,
               manual_potential_risk_level,review_decision,review_comment,reviewer,reviewed_at
        FROM event_manual_review WHERE event_id=? ORDER BY reviewed_at DESC,id DESC LIMIT 1""", eventId); }
    public Map<String, Object> routing(long eventId) { return one("""
        SELECT id,public_id,issue_code,recommended_primary_department,recommended_assist_departments_json,
               final_primary_department,final_assist_departments_json,route_reasons_json,manual_confirmed,operator,created_at
        FROM routing_record WHERE event_id=? ORDER BY created_at DESC,id DESC LIMIT 1""", eventId); }
    public List<Map<String, Object>> workOrders(long eventId) { return many("""
        SELECT public_id,title,primary_department,status,priority,assignee,handling_requirement,created_at,accepted_at,completed_at,updated_at
        FROM work_order WHERE event_id=? ORDER BY created_at DESC,id DESC""", eventId); }
    public Map<String, Object> workOrder(String publicId) { return one("""
        SELECT id,public_id,event_id,title,primary_department,status,priority,assignee,handling_requirement,created_at,accepted_at,completed_at,updated_at
        FROM work_order WHERE public_id=?""", publicId); }
    public Map<String, Object> cancellation(String publicId) { return one("""
        SELECT id,public_id,work_order_id,event_id,reason_code,reason_detail,request_status,requester,requested_at,decision_operator,decision_comment,decided_at
        FROM work_order_cancellation_request WHERE public_id=?""", publicId); }
    public Map<String, Object> pendingCancellation(long workOrderId) { return one("""
        SELECT id,public_id,work_order_id,event_id,reason_code,reason_detail,request_status,requester,requested_at,decision_operator,decision_comment,decided_at
        FROM work_order_cancellation_request WHERE work_order_id=? AND request_status='PENDING'
        ORDER BY requested_at DESC,id DESC LIMIT 1""", workOrderId); }
    public List<Map<String, Object>> timeline(long eventId) { return many("""
        SELECT public_id,operation_type,operation_summary,operator,related_public_id,created_at
        FROM event_operation_log WHERE event_id=? ORDER BY created_at DESC,id DESC""", eventId); }
    public Map<String, Object> state(long eventId) { return one("SELECT workflow_status,updated_at FROM event_demo_state WHERE event_id=?", eventId); }
    public Map<String, Object> defaultFor(String eventCode) { return one("""
        SELECT issue_code,default_work_order_title,default_handling_requirement
        FROM demo_event_workflow_default WHERE event_code=?""", eventCode); }
    public Map<String, Object> routeConfig(String issueCode) { return one("""
        SELECT mapping.primary_department_code, mapping.assist_departments_json, primary_dept.department_name AS primary_name
        FROM demo_issue_route_mapping mapping JOIN demo_department primary_dept
          ON primary_dept.department_code=mapping.primary_department_code AND primary_dept.enabled=1
        WHERE mapping.issue_code=?""", issueCode); }
    public Map<String, Object> department(String code) { return one("SELECT department_code,department_name FROM demo_department WHERE department_code=? AND enabled=1", code); }
    public boolean hasFallback(long eventId) { Integer count=jdbc.queryForObject("""
        SELECT COUNT(*) FROM content_analysis analysis JOIN event_content_relation relation ON relation.content_id=analysis.content_id
        WHERE relation.event_id=? AND relation.relation_type_code='PRIMARY_CONTENT'
          AND analysis.analysis_key='llm-analysis-v1' AND analysis.analysis_status='FALLBACK'""", Integer.class,eventId); return count!=null&&count>0; }
    public boolean crossPlatform(long eventId) { Integer count=jdbc.queryForObject("""
        SELECT COUNT(DISTINCT source.platform_id) FROM event_content_relation relation
        JOIN raw_public_opinion source ON source.id=relation.content_id
        WHERE relation.event_id=? AND relation.relation_type_code='PRIMARY_CONTENT'""", Integer.class,eventId); return count!=null&&count>1; }

    public void insertReview(long id,String publicId,long eventId,String modelCurrent,String modelPotential,String manualCurrent,String manualPotential,String decision,String comment,String reviewer,LocalDateTime time) {
        jdbc.update("INSERT INTO event_manual_review (id,public_id,event_id,model_current_risk_level,model_potential_risk_level,manual_current_risk_level,manual_potential_risk_level,review_decision,review_comment,reviewer,reviewed_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)",id,publicId,eventId,modelCurrent,modelPotential,manualCurrent,manualPotential,decision,comment,reviewer,time); }
    public void insertRouting(long id,String publicId,long eventId,String issueCode,String recommendedPrimary,String recommendedAssist,String finalPrimary,String finalAssist,String reasons,boolean confirmed,String operator) {
        jdbc.update("INSERT INTO routing_record (id,public_id,event_id,issue_code,recommended_primary_department,recommended_assist_departments_json,final_primary_department,final_assist_departments_json,route_reasons_json,manual_confirmed,operator) VALUES (?,?,?,?,?,CAST(? AS JSON),?,CAST(? AS JSON),CAST(? AS JSON),?,?)",id,publicId,eventId,issueCode,recommendedPrimary,recommendedAssist,finalPrimary,finalAssist,reasons,confirmed,operator); }
    public void insertWorkOrder(long id,String publicId,long eventId,Long routingId,String title,String department,String status,String priority,String requirement) {
        insertWorkOrder(id, publicId, eventId, routingId, title, department, status, priority, requirement, null); }
    public void insertWorkOrder(long id,String publicId,long eventId,Long routingId,String title,String department,String status,String priority,String requirement,String assignee) {
        jdbc.update("INSERT INTO work_order (id,public_id,event_id,routing_record_id,title,primary_department,status,priority,handling_requirement,assignee) VALUES (?,?,?,?,?,?,?,?,?,?)", id, publicId,eventId,routingId,title,department,status,priority,requirement,assignee); }
    public void updateWorkOrder(long id,String status,String assignee,LocalDateTime acceptedAt,LocalDateTime completedAt) {
        jdbc.update("UPDATE work_order SET status=?,assignee=COALESCE(?,assignee),accepted_at=COALESCE(?,accepted_at),completed_at=COALESCE(?,completed_at) WHERE id=?",status,assignee,acceptedAt,completedAt,id); }
    public void reassignWorkOrder(long id, String department, String assignee, String handlingRequirement) {
        jdbc.update("UPDATE work_order SET primary_department=?,assignee=?,handling_requirement=COALESCE(?,handling_requirement),updated_at=CURRENT_TIMESTAMP(3) WHERE id=?", department, assignee, handlingRequirement, id);
    }
    public void insertCancellation(long id,String publicId,long workOrderId,long eventId,String reason,String detail,String requester) {
        jdbc.update("INSERT INTO work_order_cancellation_request (id,public_id,work_order_id,event_id,reason_code,reason_detail,request_status,requester) VALUES (?,?,?,?,?,?, 'PENDING', ?)",id,publicId,workOrderId,eventId,reason,detail,requester); }
    public void decideCancellation(long id,String status,String operator,String comment,LocalDateTime decidedAt) {
        jdbc.update("UPDATE work_order_cancellation_request SET request_status=?,decision_operator=?,decision_comment=?,decided_at=? WHERE id=? AND request_status='PENDING'",status,operator,comment,decidedAt,id); }
    public void insertFeedback(long id,String publicId,long workOrderId,String result,String action,String contact,String publicResponse,String operator) {
        jdbc.update("INSERT INTO handling_feedback (id,public_id,work_order_id,handling_result,action_taken,customer_contact_result,public_response_status,feedback_operator) VALUES (?,?,?,?,?,?,?,?)",id,publicId,workOrderId,result,action,contact,publicResponse,operator); }
    public void insertObservation(long id,String publicId,long eventId,String observationStatus,String comment,String current,String potential,String decision,String operator) {
        jdbc.update("INSERT INTO observation_record (id,public_id,event_id,observation_status,observation_comment,current_risk_level,potential_risk_level,decision,operator) VALUES (?,?,?,?,?,?,?,?,?)",id,publicId,eventId,observationStatus,comment,current,potential,decision,operator); }
    public void insertLog(long id,String publicId,long eventId,String type,String summary,String operator,String related) {
        jdbc.update("INSERT INTO event_operation_log (id,public_id,event_id,operation_type,operation_summary,operator,related_public_id) VALUES (?,?,?,?,?,?,?)",id,publicId,eventId,type,summary,operator,related); }
    public void insertState(long id,String publicId,long eventId,String status) { jdbc.update("INSERT INTO event_demo_state (id,public_id,event_id,workflow_status) VALUES (?,?,?,?)",id,publicId,eventId,status); }
    public void updateState(long eventId,String status) { jdbc.update("UPDATE event_demo_state SET workflow_status=? WHERE event_id=?",status,eventId); }

    private Map<String,Object> one(String sql,Object... args) { List<Map<String,Object>> all=many(sql,args); return all.isEmpty()?null:all.getFirst(); }
    private List<Map<String,Object>> many(String sql,Object... args) { return jdbc.query(sql,(rs,row)->{Map<String,Object> value=new LinkedHashMap<>(); for(int i=1;i<=rs.getMetaData().getColumnCount();i++) value.put(rs.getMetaData().getColumnLabel(i),rs.getObject(i)); return value;},args); }
}
