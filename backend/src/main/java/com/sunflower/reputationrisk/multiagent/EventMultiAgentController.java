package com.sunflower.reputationrisk.multiagent;

import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import org.springframework.context.annotation.Profile;import org.springframework.web.bind.annotation.*;import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController @Profile({"local","mock-local"}) @RequestMapping("/api/v1")
public class EventMultiAgentController {
    private final EventMultiAgentOrchestrator service;private final AgentRunObservationService observation; public EventMultiAgentController(EventMultiAgentOrchestrator service,AgentRunObservationService observation){this.service=service;this.observation=observation;}
    @PostMapping("/events/{eventId}/multi-agent-assessments") @PreAuthorize("@localSecurity.canActOnEvent(authentication,#eventId,'OPINION_ANALYST,RISK_REVIEWER,BUSINESS_HANDLER,CONSUMER_PROTECTION,BRAND_PR,LEGAL_COMPLIANCE,MANAGER')") public ApiSuccessResponse<Map<String,Object>> assess(@PathVariable String eventId,@RequestBody(required=false) Map<String,Object> body,@RequestHeader(value="X-Demo-Operator",defaultValue="DEMO_MULTI_AGENT_OPERATOR") String operator){return ApiSuccessResponse.ok(service.assess(eventId,body==null?Map.of():body,operator));}
    @GetMapping("/events/{eventId}/multi-agent-assessments/latest") @PreAuthorize("@localSecurity.canReadEvent(authentication,#eventId)") public ApiSuccessResponse<Map<String,Object>> latest(@PathVariable String eventId){return ApiSuccessResponse.ok(service.latest(eventId));}
    @GetMapping("/events/{eventId}/multi-agent-assessments") @PreAuthorize("@localSecurity.canReadEvent(authentication,#eventId)") public ApiSuccessResponse<List<Map<String,Object>>> history(@PathVariable String eventId,@RequestParam(defaultValue="1") int pageNo,@RequestParam(defaultValue="20") int pageSize){return ApiSuccessResponse.ok(service.history(eventId,pageNo,pageSize));}
    @GetMapping("/multi-agent-assessments/{assessmentId}") public ApiSuccessResponse<Map<String,Object>> one(@PathVariable String assessmentId){return ApiSuccessResponse.ok(service.one(assessmentId));}
    @GetMapping("/agent-runs/{agentRunId}") public ApiSuccessResponse<Map<String,Object>> run(@PathVariable String agentRunId){return ApiSuccessResponse.ok(service.run(agentRunId));}
    @GetMapping("/agents/overview") public ApiSuccessResponse<Map<String,Object>> overview(){return ApiSuccessResponse.ok(observation.overview());}
    @GetMapping("/agents/runs") public ApiSuccessResponse<Map<String,Object>> runs(@RequestParam(required=false) String eventCode,@RequestParam(required=false) String agentKey,@RequestParam(required=false) String status,@RequestParam(required=false) String generationMode,@RequestParam(required=false) String modelName,@RequestParam(required=false) String createdFrom,@RequestParam(required=false) String createdTo,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiSuccessResponse.ok(observation.runs(eventCode,agentKey,status,generationMode,modelName,createdFrom,createdTo,page,size));}
}
