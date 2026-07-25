package com.sunflower.reputationrisk.demo.fasttrack;

import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.List;
import java.util.Map;

@RestController
@Profile({"local","mock-local"})
@RequestMapping("/api/v1")
public class DemoFastTrackController {
    private final DemoFastTrackService service;
    public DemoFastTrackController(DemoFastTrackService service){this.service=service;}
    @GetMapping("/work-orders") public ApiSuccessResponse<Map<String,Object>> workOrders(@RequestParam(required=false) String statusCode,@RequestParam(required=false) String priority,@RequestParam(required=false) String primaryDepartmentCode,@RequestParam(required=false) String eventCode,@RequestParam(required=false) String keyword,@RequestParam(required=false) String createdFrom,@RequestParam(required=false) String createdTo,@RequestParam(required=false) String sort,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size,HttpServletRequest request){return ApiSuccessResponse.ok(service.workOrders(statusCode,priority,primaryDepartmentCode,eventCode,keyword,createdFrom,createdTo,sort,page,size,LocalAuthContext.current(request)));}
    @GetMapping("/events/workflow-summaries") public ApiSuccessResponse<List<Map<String,Object>>> workflows(HttpServletRequest request){return ApiSuccessResponse.ok(service.workflowSummaries(LocalAuthContext.current(request)));}
    @GetMapping("/dashboard/demo-overview") public ApiSuccessResponse<Map<String,Object>> dashboard(HttpServletRequest request){return ApiSuccessResponse.ok(service.dashboard(LocalAuthContext.current(request)));}
    @GetMapping("/dashboard/management-overview") public ApiSuccessResponse<Map<String,Object>> managementDashboard(HttpServletRequest request){return ApiSuccessResponse.ok(service.managementOverview(LocalAuthContext.current(request)));}
    @PostMapping("/events/{eventId}/knowledge-candidates") @PreAuthorize("@localSecurity.canActOnEvent(authentication,#eventId,'OPINION_ANALYST,BUSINESS_HANDLER,CONSUMER_PROTECTION,BRAND_PR,MANAGER')") public ApiSuccessResponse<Map<String,Object>> createKnowledge(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> input,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_KNOWLEDGE_EDITOR") String operator){return ApiSuccessResponse.ok(service.createKnowledge(eventId,input==null?Map.of():input,operator));}
    @GetMapping("/knowledge-candidates") public ApiSuccessResponse<Map<String,Object>> knowledge(@RequestParam(required=false) String candidateType,@RequestParam(required=false) String status,@RequestParam(required=false) String businessCategory,@RequestParam(required=false) String department,@RequestParam(required=false) String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiSuccessResponse.ok(service.knowledgeList(candidateType,status,businessCategory,department,keyword,page,size));}
    @GetMapping("/knowledge-candidates/{candidateId}") public ApiSuccessResponse<Map<String,Object>> knowledgeOne(@PathVariable String candidateId){return ApiSuccessResponse.ok(service.knowledge(candidateId));}
}
