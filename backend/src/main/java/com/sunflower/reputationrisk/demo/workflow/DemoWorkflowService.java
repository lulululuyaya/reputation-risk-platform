package com.sunflower.reputationrisk.demo.workflow;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import com.sunflower.reputationrisk.notification.NotificationService;
import com.sunflower.reputationrisk.notification.NotificationType;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Deliberately small, auditable Demo workflow. All business writes go through this service. */
@Service
@Profile({"local", "mock-local"})
public class DemoWorkflowService {
    private static final List<String> RISK = List.of("LOW","MEDIUM","HIGH","CRITICAL");
    private static final List<String> CANCELLATION_REASONS = List.of("DUPLICATE","CREATED_BY_MISTAKE","EVENT_MERGED","FALSE_POSITIVE","ROUTING_ERROR");
    private static final String RISK_START_DEMO_EVENT = "EVT-000SMX3R5ZM01";
    private static final String RISK_START_DEMO_ROUTE_ISSUE = "INSTALLMENT_PRODUCT";
    private final DemoWorkflowRepository repo; private final DistributedIdGenerator ids; private final ObjectMapper json; private final NotificationService notifications;
    public DemoWorkflowService(DemoWorkflowRepository repo, DistributedIdGenerator ids, ObjectMapper json) { this(repo, ids, json, Optional.empty()); }
    @Autowired
    public DemoWorkflowService(DemoWorkflowRepository repo, DistributedIdGenerator ids, ObjectMapper json, Optional<NotificationService> notifications) { this.repo=repo;this.ids=ids;this.json=json;this.notifications=notifications.orElse(null); }

    public Map<String,Object> overview(String eventCode) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id");
        Map<String,Object> output=new LinkedHashMap<>(); output.put("eventId",eventCode); output.put("workflowStatus",state(eventId)); output.put("risk",risk(event));
        output.put("latestReview",review(eventId)); output.put("latestRouting",routing(eventId)); output.put("workOrders",workOrders(eventId)); output.put("demoDefault",defaultFor(eventCode));
        return output;
    }
    public Map<String,Object> latestReview(String eventCode) { return review(number(requireEvent(eventCode),"id")); }
    public Map<String,Object> latestRouting(String eventCode) { return routing(number(requireEvent(eventCode),"id")); }
    public List<Map<String,Object>> timeline(String eventCode) { return repo.timeline(number(requireEvent(eventCode),"id")); }
    public List<Map<String,Object>> workOrders(String eventCode) { return workOrders(number(requireEvent(eventCode),"id")); }
    public Map<String,Object> workOrder(String id) { Map<String,Object> row=repo.workOrder(id); if(row==null) throw new DemoWorkflowNotFoundException("工单不存在："+id); return publicWorkOrder(row); }

    @Transactional
    public Map<String,Object> submitReview(String eventCode,Map<String,Object> input,String operator) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); Map<String,Object> model=risk(event);
        String decision=enumValue(input,"reviewDecision",List.of("CONFIRMED","MODIFIED","RETURNED"),"CONFIRMED");
        String current=riskValue(input,"manualCurrentRiskLevel", decision.equals("CONFIRMED") ? text(model,"currentRiskLevel") : null);
        String potential=riskValue(input,"manualPotentialRiskLevel", decision.equals("CONFIRMED") ? text(model,"potentialRiskLevel") : null);
        String reviewId=publicId("REV"); LocalDateTime now=LocalDateTime.now();
        repo.insertReview(decode(reviewId),reviewId,eventId,text(model,"currentRiskLevel"),text(model,"potentialRiskLevel"),current,potential,decision,nullable(input,"reviewComment"),operator,now);
        transition(eventId,"REVIEW",operator,"人工复核已"+(decision.equals("MODIFIED")?"修改":"提交"),reviewId);
        return review(eventId);
    }

    public Map<String,Object> recommend(String eventCode,Map<String,Object> input) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); Map<String,Object> defaults=defaultFor(eventCode);
        // The stable demo event has a route-only business mapping. It does not
        // populate any work-order title or handling requirement.
        String issue=nonnull(nullable(input,"issueCode"), defaults==null?null:text(defaults,"issueCode"), routeIssue(eventCode, text(event,"issue_code")));
        Map<String,Object> mapping=issue==null?null:repo.routeConfig(issue); Map<String,Object> risk=risk(event);
        boolean fallback=booleanValue(input,"analysisFallback",repo.hasFallback(eventId)); boolean cross=booleanValue(input,"crossPlatform",repo.crossPlatform(eventId));
        boolean media=booleanValue(input,"mediaInvolved",false), kol=booleanValue(input,"kolInvolved",false);
        List<String> assists=mapping==null?new ArrayList<>():strings(mapping.get("assist_departments_json"));
        List<Map<String,Object>> reasons=new ArrayList<>(); boolean manual=false;
        String primary=mapping==null?null:text(mapping,"primary_department_code");
        if(primary==null){manual=true;reasons.add(reason("ISSUE_MAPPING_NOT_FOUND","未找到启用的演示映射，需人工确认"));}
        else reasons.add(reason("DEMO_ISSUE_MAPPING","Demo 映射："+issue));
        if(RISK.indexOf(text(risk,"currentRiskLevel"))>=2||RISK.indexOf(text(risk,"potentialRiskLevel"))>=2){manual=true;reasons.add(reason("RISK_LEVEL_REVIEW","HIGH/CRITICAL 风险需人工确认"));}
        if(fallback){manual=true;reasons.add(reason("FALLBACK_REVIEW","存在模型降级分析，需人工确认"));}
        if(cross||media||kol){if(!assists.contains("OPINION_PR"))assists.add("OPINION_PR");reasons.add(reason("OPINION_ESCALATION","跨平台、媒体或KOL信号触发舆情协同"));}
        return routeResponse(issue,primary,assists,reasons,manual,false,null);
    }

    @Transactional
    public Map<String,Object> confirmRouting(String eventCode,Map<String,Object> input,String operator) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); Map<String,Object> recommendation=recommend(eventCode,input);
        String primary=nonnull(nullable(input,"finalPrimaryDepartment"),text(recommendation,"recommendedPrimaryDepartmentCode"));
        if(primary==null||repo.department(primary)==null) throw new IllegalArgumentException("finalPrimaryDepartment 必须是已启用的演示部门");
        List<String> assists=stringInput(input.get("finalAssistDepartments")); if(assists.isEmpty()) assists=strings(recommendation.get("recommendedAssistDepartments"));
        for(String assistant:assists) if(repo.department(assistant)==null) throw new IllegalArgumentException("协同部门不存在或未启用："+assistant);
        assists=assists.stream().filter(value->!value.equals(primary)).distinct().toList();
        String routeId=publicId("ROU"); String reasons=write(recommendation.get("routeReasons"));
        repo.insertRouting(decode(routeId),routeId,eventId,text(recommendation,"issueCode"),text(recommendation,"recommendedPrimaryDepartmentCode"),write(recommendation.get("recommendedAssistDepartmentCodes")),primary,write(assists),reasons,true,operator);
        transition(eventId,"ROUTED",operator,"部门路由已人工确认",routeId);
        return routing(eventId);
    }

    @Transactional
    public Map<String,Object> createWorkOrder(String eventCode,Map<String,Object> input,String operator) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); Map<String,Object> route=repo.routing(eventId);
        if(route==null||text(route,"final_primary_department")==null) throw new IllegalStateException("请先确认部门路由");
        Map<String,Object> defaults=defaultFor(eventCode); String workId=publicId("WO"); String title=nonnull(nullable(input,"title"),defaults==null?null:text(defaults,"default_work_order_title"),"【Demo】事件处置工单");
        String requirement=nonnull(nullable(input,"handlingRequirement"),defaults==null?null:text(defaults,"defaultHandlingRequirement"));
        String priority=nonnull(nullable(input,"priority"),text(risk(event),"potentialRiskLevel"),"MEDIUM"); if(!RISK.contains(priority)) throw new IllegalArgumentException("priority 无效");
        String assignedUser = nullable(input, "assignedUserId");
        if (assignedUser == null) repo.insertWorkOrder(decode(workId),workId,eventId,numberOrNull(route,"id"),title,text(route,"final_primary_department"),WorkOrderStatusAdapter.toPersistedStatus("ASSIGNED"),priority,requirement);
        else repo.insertWorkOrder(decode(workId),workId,eventId,numberOrNull(route,"id"),title,text(route,"final_primary_department"),WorkOrderStatusAdapter.toPersistedStatus("ASSIGNED"),priority,requirement,assignedUser);
        log(eventId,"WORK_ORDER_CREATED","已创建处置工单",operator,workId);
        if (notifications != null) notifications.createForWorkOrder(workId, NotificationType.WORK_ORDER_ASSIGNED, "CREATE");
        return workOrder(workId);
    }

    @Transactional
    public Map<String,Object> reassign(String workId, Map<String,Object> input, String operator, LocalUser user) {
        Map<String,Object> work=repo.workOrder(workId); if(work==null) throw new DemoWorkflowNotFoundException("工单不存在："+workId);
        String status=WorkOrderStatusAdapter.toDomainStatus(text(work,"status"));
        if (List.of("COMPLETED", "CANCELLED", "REJECTED").contains(status)) throw new IllegalStateException("当前工单状态不允许重新派发");
        String department=nonnull(nullable(input,"primaryDepartmentCode"), text(work,"primary_department"));
        if (repo.department(department)==null) throw new IllegalArgumentException("主责部门不存在或未启用："+department);
        String assignee=nullable(input,"assignedUserId");
        if (Objects.equals(department,text(work,"primary_department")) && Objects.equals(assignee,text(work,"assignee"))) throw new IllegalArgumentException("主责部门和经办人未发生变化");
        repo.reassignWorkOrder(number(work,"id"),department,assignee,nullable(input,"handlingRequirement"));
        log(number(work,"event_id"),"WORK_ORDER_REASSIGNED","工单已重新派发",operator,workId);
        if (notifications != null) {
            String idempotencyKey = nullable(input, "idempotencyKey");
            if (idempotencyKey == null) idempotencyKey = "REASSIGN:" + department + ":" + (assignee == null ? "DEPARTMENT" : assignee);
            notifications.createForWorkOrder(workId, NotificationType.WORK_ORDER_REASSIGNED, idempotencyKey);
        }
        return workOrder(workId);
    }

    @Transactional public Map<String,Object> accept(String workId,String operator) { return changeWork(workId,"ASSIGNED","ACCEPTED",operator,null,"工单已接单"); }
    @Transactional public Map<String,Object> start(String workId,String operator) { return changeWork(workId,"ACCEPTED","IN_PROGRESS",operator,null,"工单进入处理中"); }
    @Transactional public Map<String,Object> feedback(String workId,Map<String,Object> input,String operator) {
        Map<String,Object> work=repo.workOrder(workId); requireStatus(work,"IN_PROGRESS"); String feedbackId=publicId("FDB");
        String handlingResult=nullable(input,"handlingResult"), actionTaken=nullable(input,"actionTaken");
        repo.insertFeedback(decode(feedbackId),feedbackId,number(work,"id"),handlingResult,actionTaken,nullable(input,"customerContactResult"),nullable(input,"publicResponseStatus"),operator);
        log(number(work,"event_id"),"WORK_ORDER_FEEDBACK","提交阶段反馈："+preview(nonnull(handlingResult,actionTaken,"暂无反馈内容")),operator,feedbackId); return workOrder(workId);
    }
    @Transactional public Map<String,Object> complete(String workId,String operator) { return changeWork(workId,"IN_PROGRESS","COMPLETED",operator,LocalDateTime.now(),"工单处理已完成"); }

    @Transactional
    public Map<String,Object> requestCancellation(String workId,Map<String,Object> input,String operator,LocalUser user) {
        Map<String,Object> work=repo.workOrder(workId); if(work==null) throw new DemoWorkflowNotFoundException("工单不存在："+workId);
        String status=WorkOrderStatusAdapter.toDomainStatus(text(work,"status")); if(List.of("COMPLETED","CANCELLED","REJECTED").contains(status)) throw new IllegalStateException("当前工单状态不允许申请取消");
        if(repo.pendingCancellation(number(work,"id"))!=null) throw new IllegalStateException("该工单已有待确认取消申请");
        String reason=enumValue(input,"reasonCode",CANCELLATION_REASONS,"DUPLICATE"); requireCancellationRequester(user,operator,work,reason);
        String cancellationId=publicId("CAN"); repo.insertCancellation(decode(cancellationId),cancellationId,number(work,"id"),number(work,"event_id"),reason,nullable(input,"reasonDetail"),operator);
        log(number(work,"event_id"),"WORK_ORDER_CANCEL_REQUESTED",cancellationReasonLabel(reason)+"取消申请已提交，等待最终确认",operator,cancellationId);
        return workOrder(workId);
    }

    @Transactional
    public Map<String,Object> confirmCancellation(String workId,String cancellationId,Map<String,Object> input,String operator,LocalUser user) {
        Map<String,Object> work=repo.workOrder(workId); if(work==null) throw new DemoWorkflowNotFoundException("工单不存在："+workId);
        Map<String,Object> cancellation=repo.cancellation(cancellationId); if(cancellation==null||number(cancellation,"work_order_id")!=number(work,"id")) throw new DemoWorkflowNotFoundException("取消申请不存在："+cancellationId);
        if(!"PENDING".equals(text(cancellation,"request_status"))) throw new IllegalStateException("该取消申请已处理");
        String reason=text(cancellation,"reason_code"); requireCancellationApprover(user,work,reason);
        repo.decideCancellation(number(cancellation,"id"),"APPROVED",operator,nullable(input,"decisionComment"),LocalDateTime.now());
        repo.updateWorkOrder(number(work,"id"),WorkOrderStatusAdapter.toPersistedStatus("CANCELLED"),null,null,LocalDateTime.now());
        log(number(work,"event_id"),"WORK_ORDER_CANCELLED",cancellationReasonLabel(reason)+"取消已确认；事件未自动关闭",operator,cancellationId);
        return workOrder(workId);
    }

    @Transactional
    public Map<String,Object> rejectCancellation(String workId,String cancellationId,Map<String,Object> input,String operator,LocalUser user) {
        Map<String,Object> work=repo.workOrder(workId); if(work==null) throw new DemoWorkflowNotFoundException("工单不存在："+workId);
        Map<String,Object> cancellation=repo.cancellation(cancellationId); if(cancellation==null||number(cancellation,"work_order_id")!=number(work,"id")) throw new DemoWorkflowNotFoundException("取消申请不存在："+cancellationId);
        if(!"PENDING".equals(text(cancellation,"request_status"))) throw new IllegalStateException("该取消申请已处理");
        requireCancellationApprover(user,work,text(cancellation,"reason_code"));
        repo.decideCancellation(number(cancellation,"id"),"REJECTED",operator,nullable(input,"decisionComment"),LocalDateTime.now());
        log(number(work,"event_id"),"WORK_ORDER_CANCEL_REJECTED","取消申请已驳回，工单保持原状态",operator,cancellationId);
        return workOrder(workId);
    }

    @Transactional public Map<String,Object> observe(String eventCode,Map<String,Object> input,String operator) { return observation(eventCode,input,operator,"CONTINUE_OBSERVING","OBSERVING","事件进入观察状态"); }
    @Transactional public Map<String,Object> close(String eventCode,Map<String,Object> input,String operator) { return observation(eventCode,input,operator,"CLOSE","CLOSED","事件已关闭（Demo）"); }
    @Transactional public Map<String,Object> reopen(String eventCode,Map<String,Object> input,String operator) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); String before=state(eventId); if(!List.of("OBSERVING","CLOSED").contains(before)) throw new IllegalStateException("仅观察中或已关闭事件可以重开");
        Map<String,Object> risk=risk(event); String obsId=publicId("OBS"); repo.insertObservation(decode(obsId),obsId,eventId,"REOPENED",nullable(input,"observationComment"),text(risk,"currentRiskLevel"),text(risk,"potentialRiskLevel"),"REOPEN",operator);
        transition(eventId,"REOPENED",operator,"事件重新开启",obsId); transition(eventId,"REVIEW",operator,"重开后进入人工复核",obsId); return overview(eventCode);
    }

    private Map<String,Object> observation(String eventCode,Map<String,Object> input,String operator,String decision,String state,String message) {
        Map<String,Object> event=requireEvent(eventCode); long eventId=number(event,"id"); Map<String,Object> risk=risk(event); String id=publicId("OBS");
        repo.insertObservation(decode(id),id,eventId,state,nullable(input,"observationComment"),text(risk,"currentRiskLevel"),text(risk,"potentialRiskLevel"),decision,operator); transition(eventId,state,operator,message,id); return overview(eventCode);
    }
    private String routeIssue(String eventCode, String eventIssueCode) { return RISK_START_DEMO_EVENT.equals(eventCode) ? RISK_START_DEMO_ROUTE_ISSUE : eventIssueCode; }
    private Map<String,Object> changeWork(String publicId,String expected,String next,String operator,LocalDateTime completed,String message) {
        Map<String,Object> work=repo.workOrder(publicId); requireStatus(work,expected); LocalDateTime accepted=next.equals("ACCEPTED")?LocalDateTime.now():null;
        repo.updateWorkOrder(number(work,"id"),WorkOrderStatusAdapter.toPersistedStatus(next),next.equals("ACCEPTED")?operator:null,accepted,completed); long eventId=number(work,"event_id");
        if(next.equals("IN_PROGRESS")) transition(eventId,"PROCESSING",operator,message,publicId); else log(eventId,"WORK_ORDER_"+next,message,operator,publicId); return workOrder(publicId);
    }
    private void requireStatus(Map<String,Object> work,String expected) { if(work==null) throw new DemoWorkflowNotFoundException("工单不存在"); if(!expected.equals(WorkOrderStatusAdapter.toDomainStatus(text(work,"status")))) throw new IllegalStateException("当前工单状态不允许该操作"); }
    private void requireCancellationRequester(LocalUser user,String operator,Map<String,Object> work,String reason) { if(user==null)return; boolean creator=operator!=null&&operator.equals(workCreator(number(work,"event_id"),text(work,"public_id"))); boolean allowed=switch(reason){case "DUPLICATE"->hasAny(user,"BUSINESS_HANDLER","CONSUMER_PROTECTION","BRAND_PR","MANAGER","OPINION_ANALYST");case "CREATED_BY_MISTAKE"->user.hasRole("OPINION_ANALYST")||creator;case "EVENT_MERGED"->user.hasRole("OPINION_ANALYST");case "FALSE_POSITIVE"->hasAny(user,"OPINION_ANALYST","RISK_REVIEWER");case "ROUTING_ERROR"->hasAny(user,"MANAGER","OPINION_ANALYST");default->false;}; if(!allowed)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,"当前角色不能以该原因发起取消申请");}
    private void requireCancellationApprover(LocalUser user,Map<String,Object> work,String reason) { if(user==null)return; boolean allowed=switch(reason){case "DUPLICATE"->user.hasRole("OPINION_ANALYST")||user.hasRole("MANAGER");case "CREATED_BY_MISTAKE","EVENT_MERGED","ROUTING_ERROR"->user.hasRole("OPINION_ANALYST");case "FALSE_POSITIVE"->user.hasRole("OPINION_ANALYST")||user.hasRole("RISK_REVIEWER");default->false;}; if(!allowed)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,"当前角色不能最终确认该取消原因");}
    private boolean hasAny(LocalUser user,String... roles){for(String role:roles)if(user.hasRole(role))return true;return false;}
    private String workCreator(long eventId,String workId){return repo.timeline(eventId).stream().filter(row->"WORK_ORDER_CREATED".equals(text(row,"operation_type"))&&workId.equals(text(row,"related_public_id"))).map(row->text(row,"operator")).findFirst().orElse(null);}
    private String cancellationReasonLabel(String reason){return switch(reason){case "DUPLICATE"->"重复工单";case "CREATED_BY_MISTAKE"->"创建错误";case "EVENT_MERGED"->"事件合并";case "FALSE_POSITIVE"->"误报/不相关";case "ROUTING_ERROR"->"路由错误";default->reason;};}
    private void transition(long eventId,String next,String operator,String summary,String related) { ensureState(eventId); repo.updateState(eventId,next); log(eventId,"EVENT_"+next,summary,operator,related); }
    private void ensureState(long eventId) { if(repo.state(eventId)!=null)return; String id=publicId("EWS");repo.insertState(decode(id),id,eventId,"ANALYZED");log(eventId,"EVENT_ANALYZED","已载入模型辅助/工程验证风险结果","SYSTEM_DEMO",null); }
    private void log(long eventId,String type,String summary,String operator,String related) { String id=publicId("OPL");repo.insertLog(decode(id),id,eventId,type,summary,operator,related); }
    private String state(long eventId) { Map<String,Object> value=repo.state(eventId); return value==null?"ANALYZED":text(value,"workflow_status"); }
    private Map<String,Object> risk(Map<String,Object> event) { Map<String,Object> assessed=repo.risk(number(event,"id")); Map<String,Object> result=new LinkedHashMap<>(); if(assessed==null){result.put("source","PROVISIONAL_EVENT_SUMMARY");result.put("label","工程验证结果：当前没有 M4 正式风险记录，展示 M3 事件摘要风险。");result.put("currentRiskLevel",text(event,"current_risk_level"));result.put("potentialRiskLevel",text(event,"potential_risk_level"));result.put("confidence",null);}else{result.put("source","EVENT_RISK_ASSESSMENT");result.put("label","模型辅助结果 / 工程验证数据");result.put("currentRiskLevel",text(assessed,"current_risk_level"));result.put("potentialRiskLevel",text(assessed,"potential_risk_level"));result.put("confidence",assessed.get("confidence"));result.put("assessmentKey",text(assessed,"assessment_key"));result.put("ruleVersion",text(assessed,"rule_version"));}return result; }
    private Map<String,Object> review(long eventId) { Map<String,Object> row=repo.review(eventId); if(row==null)return null; return keys(row,Map.of("reviewId","public_id","modelCurrentRiskLevel","model_current_risk_level","modelPotentialRiskLevel","model_potential_risk_level","manualCurrentRiskLevel","manual_current_risk_level","manualPotentialRiskLevel","manual_potential_risk_level","reviewDecision","review_decision","reviewComment","review_comment","reviewer","reviewer","reviewedAt","reviewed_at")); }
    private Map<String,Object> routing(long eventId) { Map<String,Object> row=repo.routing(eventId); if(row==null)return null; Map<String,Object> base=routeResponse(text(row,"issue_code"),text(row,"recommended_primary_department"),strings(row.get("recommended_assist_departments_json")),objects(row.get("route_reasons_json")),false,Boolean.TRUE.equals(row.get("manual_confirmed")),text(row,"public_id"));base.put("finalPrimaryDepartment",department(text(row,"final_primary_department")));base.put("finalAssistDepartments",departments(strings(row.get("final_assist_departments_json"))));base.put("operator",text(row,"operator"));base.put("createdAt",row.get("created_at"));return base; }
    private Map<String,Object> routeResponse(String issue,String primary,List<String> assists,List<Map<String,Object>> reasons,boolean manual,boolean confirmed,String publicId) { Map<String,Object> out=new LinkedHashMap<>();out.put("routingId",publicId);out.put("issueCode",issue);out.put("recommendedPrimaryDepartmentCode",primary);out.put("recommendedPrimaryDepartment",department(primary));out.put("recommendedAssistDepartments",departments(assists));out.put("recommendedAssistDepartmentCodes",assists);out.put("routeReasons",reasons);out.put("manualReviewRequired",manual);out.put("manualConfirmed",confirmed);out.put("routingRuleVersion","DEMO_BASELINE_V1");return out; }
    private List<Map<String,Object>> workOrders(long eventId) { return repo.workOrders(eventId).stream().map(this::publicWorkOrder).toList(); }
    private Map<String,Object> publicWorkOrder(Map<String,Object> row) { Map<String,Object> value=keys(row,Map.ofEntries(Map.entry("workOrderId","public_id"),Map.entry("title","title"),Map.entry("primaryDepartment","primary_department"),Map.entry("priority","priority"),Map.entry("assignee","assignee"),Map.entry("handlingRequirement","handling_requirement"),Map.entry("createdAt","created_at"),Map.entry("acceptedAt","accepted_at"),Map.entry("completedAt","completed_at"),Map.entry("updatedAt","updated_at"))); value.put("status",WorkOrderStatusAdapter.toDomainStatus(text(row,"status"))); return value; }
    private Map<String,Object> defaultFor(String eventCode) { Map<String,Object> row=repo.defaultFor(eventCode);return row==null?null:keys(row,Map.of("issueCode","issue_code","defaultWorkOrderTitle","default_work_order_title","defaultHandlingRequirement","default_handling_requirement")); }
    private Map<String,Object> requireEvent(String code) { if(code==null||!code.startsWith("EVT-"))throw new IllegalArgumentException("eventId 必须是 EVT-* 公开编号");Map<String,Object> row=repo.event(code);if(row==null)throw new DemoWorkflowNotFoundException("事件不存在："+code);return row; }
    private String publicId(String kind) { long id=ids.nextId();return PublicIdCodec.encode(kind,null,id); } private long decode(String id){return PublicIdCodec.decode(id);} private long number(Map<String,Object> row,String key){return ((Number)Objects.requireNonNull(row.get(key),key)).longValue();} private Long numberOrNull(Map<String,Object> row,String key){Object v=row.get(key);return v instanceof Number n?n.longValue():null;}
    private String text(Map<String,Object> row,String key){Object value=row==null?null:row.get(key);return value==null?null:String.valueOf(value);} private String nullable(Map<String,Object> input,String key){Object value=input==null?null:input.get(key);return value instanceof String s&&!s.isBlank()?s.trim():null;} private String nonnull(String... values){for(String value:values)if(value!=null&&!value.isBlank())return value;return null;} private boolean booleanValue(Map<String,Object> input,String key,boolean fallback){Object value=input==null?null:input.get(key);return value instanceof Boolean bool?bool:fallback;}
    private String preview(String value){if(value==null)return "暂无反馈内容";String normalized=value.replaceAll("\\s+"," ").trim();return normalized.length()>80?normalized.substring(0,80)+"…":normalized;}
    private String enumValue(Map<String,Object> input,String key,List<String> allowed,String fallback){String value=nonnull(nullable(input,key),fallback);if(!allowed.contains(value))throw new IllegalArgumentException(key+" 无效");return value;} private String riskValue(Map<String,Object> input,String key,String fallback){String value=nonnull(nullable(input,key),fallback);if(value!=null&&!RISK.contains(value))throw new IllegalArgumentException(key+" 无效");return value;}
    private Map<String,Object> reason(String code,String detail){return Map.of("code",code,"detail",detail);} private Map<String,Object> department(String code){if(code==null)return null;Map<String,Object> row=repo.department(code);return row==null?null:Map.of("code",text(row,"department_code"),"name",text(row,"department_name"));} private List<Map<String,Object>> departments(List<String> codes){return codes.stream().map(this::department).filter(Objects::nonNull).toList();}
    private List<String> stringInput(Object value){if(value instanceof Collection<?> values)return values.stream().filter(String.class::isInstance).map(String.class::cast).filter(v->!v.isBlank()).toList();return List.of();} private List<String> strings(Object raw){if(raw==null)return List.of();if(raw instanceof String string){try{return json.readValue(string,new TypeReference<List<String>>(){});}catch(Exception ignored){return List.of();}}if(raw instanceof Collection<?> values)return values.stream().map(String::valueOf).toList();return List.of();} private List<Map<String,Object>> objects(Object raw){if(raw==null)return List.of();try{return json.readValue(String.valueOf(raw),new TypeReference<List<Map<String,Object>>>(){});}catch(Exception ignored){return List.of();}} private String write(Object value){try{return json.writeValueAsString(value==null?List.of():value);}catch(Exception exception){throw new IllegalStateException("Demo JSON 序列化失败",exception);}}
    private Map<String,Object> keys(Map<String,Object> input,Map<String,String> names){Map<String,Object> result=new LinkedHashMap<>();names.forEach((to,from)->result.put(to,input.get(from)));return result;}
}
